package com.thevault.domain.usecase

import com.thevault.domain.model.BackupShrinkException
import com.thevault.domain.model.SessionExpiredException
import com.thevault.domain.model.VaultContent
import com.thevault.domain.repository.SettingsRepository
import com.thevault.domain.repository.VaultRepository
import kotlinx.coroutines.flow.first

/** Outcome of an automatic backup. */
enum class AutoBackupResult {
    /** Turned off, signed out, or nothing to save. */
    SKIPPED,

    /** Same collection as the last automatic backup. */
    UNCHANGED,

    /** Backup sent. */
    SAVED,

    /** Refused: it holds far fewer items than the saved one, the user has to confirm. */
    NEEDS_CONFIRMATION,

    /** The user has to sign in again. */
    SESSION_EXPIRED,

    /** Offline or server error, to retry. */
    FAILED,
}

/**
 * Backs up the collection without the user, when it changed. Never replaces a much bigger backup.
 *
 * @param backup Collects the content of a backup.
 * @param repository Vault repository.
 * @param settings Local settings (switch, last outcome, last content sent).
 */
class AutoBackupUseCase(
    private val backup: BackupVaultUseCase,
    private val repository: VaultRepository,
    private val settings: SettingsRepository,
) {
    /** Runs one backup, with the effective [values] for share links, and records its outcome. */
    suspend operator fun invoke(values: Map<String, Double?>): AutoBackupResult = run(values).also { settings.set(KEY_STATUS, it.name) }

    private suspend fun run(values: Map<String, Double?>): AutoBackupResult {
        val account = repository.observeAccount().first()
        if (account == null || settings.get(KEY_ENABLED) == OFF) return AutoBackupResult.SKIPPED
        // Even without changes: the session must not run out while the app is installed.
        // Any other failure (offline, older server) is left to the upload.
        if (repository.renewSession().exceptionOrNull() is SessionExpiredException) return AutoBackupResult.SESSION_EXPIRED
        return save(account.email, backup.content(values))
    }

    private suspend fun save(
        email: String,
        content: VaultContent,
    ): AutoBackupResult {
        if (content.isEmpty()) return AutoBackupResult.SKIPPED
        val fingerprint = "$email:${content.fingerprint()}"
        if (settings.get(KEY_FINGERPRINT) == fingerprint) return AutoBackupResult.UNCHANGED
        return repository.upload(content).fold(
            onSuccess = {
                settings.set(KEY_FINGERPRINT, fingerprint)
                AutoBackupResult.SAVED
            },
            onFailure = {
                when (it) {
                    is BackupShrinkException -> AutoBackupResult.NEEDS_CONFIRMATION
                    is SessionExpiredException -> AutoBackupResult.SESSION_EXPIRED
                    else -> AutoBackupResult.FAILED
                }
            },
        )
    }

    private fun VaultContent.isEmpty() = games.isEmpty() && consoles.isEmpty() && accessories.isEmpty() && sets.isEmpty()

    // Without the values: quotes move every day and would push real changes out of the ten kept
    // backups. Text rather than hashCode() of the items: enum hashes change at each launch.
    private fun VaultContent.fingerprint(): String =
        listOf(games, consoles, accessories, sets).joinToString("-") { list ->
            val text = list.map { it.toString() }.sorted().joinToString("\n")
            "${text.length}.${text.hashCode()}"
        }

    /** Setting keys. */
    companion object {
        /** Switch: on unless set to [OFF]. */
        const val KEY_ENABLED = "backup.auto"

        /** Name of the last [AutoBackupResult]. */
        const val KEY_STATUS = "backup.auto.status"

        /** Value of [KEY_ENABLED] when turned off. */
        const val OFF = "0"

        private const val KEY_FINGERPRINT = "backup.auto.fingerprint"
    }
}
