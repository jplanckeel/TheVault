package com.thevault.data.repository

import com.thevault.data.mapper.toDomain
import com.thevault.data.mapper.toDto
import com.thevault.data.remote.VaultRemoteDataSource
import com.thevault.data.remote.dto.ShareDto
import com.thevault.data.remote.dto.ShareRequestDto
import com.thevault.domain.model.Account
import com.thevault.domain.model.BackupVersion
import com.thevault.domain.model.SessionExpiredException
import com.thevault.domain.model.ShareLink
import com.thevault.domain.model.ShareScope
import com.thevault.domain.model.VaultContent
import com.thevault.domain.repository.SettingsRepository
import com.thevault.domain.repository.VaultRepository
import io.ktor.client.plugins.ClientRequestException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.time.Clock

/**
 * [VaultRepository] keeping the session in the local settings.
 *
 * @param remote Backend API.
 * @param settings Local settings (token, email, name).
 * @param webOrigin Origin of the web app serving `/share/{token}`.
 * @param clock Time source.
 */
class VaultRepositoryImpl(
    private val remote: VaultRemoteDataSource,
    private val settings: SettingsRepository,
    private val webOrigin: String,
    private val clock: Clock = Clock.System,
) : VaultRepository {
    override fun observeAccount(): Flow<Account?> =
        combine(settings.observe(KEY_TOKEN), settings.observe(KEY_EMAIL), settings.observe(KEY_NAME)) { token, email, name ->
            if (token.isNullOrBlank() || email == null) null else Account(email, name.orEmpty())
        }

    override suspend fun login(
        email: String,
        password: String,
    ): Result<Account> =
        attempt {
            val response = remote.login(email, password)
            settings.set(KEY_TOKEN, response.token)
            settings.set(KEY_EMAIL, response.user.email)
            settings.set(KEY_NAME, response.user.name)
            Account(response.user.email, response.user.name)
        }

    override suspend fun renewSession(): Result<Unit> =
        authenticated { token ->
            val fresh = remote.refresh(token).token
            // Signed out in the meantime: do not bring the session back.
            if (settings.get(KEY_TOKEN) == token) settings.set(KEY_TOKEN, fresh)
        }

    override suspend fun deleteAccount(password: String): Result<Unit> =
        authenticated { token -> remote.deleteAccount(token, password) }.onSuccess {
            logout()
            settings.set(KEY_EMAIL, "")
            settings.set(KEY_NAME, "")
        }

    override suspend fun logout() {
        settings.set(KEY_TOKEN, "")
    }

    override suspend fun upload(
        content: VaultContent,
        force: Boolean,
    ): Result<String> = authenticated { token -> remote.putBackup(token, content.toDto(clock.now().toString()), force).updatedAt }

    override suspend fun download(version: Long?): Result<VaultContent> =
        authenticated { token -> remote.getBackup(token, version).toDomain() }

    override suspend fun backupVersions(): Result<List<BackupVersion>> =
        authenticated { token -> remote.backupVersions(token).map { BackupVersion(it.id, it.itemCount, it.createdAt) } }

    override suspend fun shares(): Result<List<ShareLink>> =
        authenticated { token -> remote.listShares(token).mapNotNull { it.toDomain() } }

    override suspend fun createShare(
        scope: ShareScope,
        title: String,
        hidePrices: Boolean,
    ): Result<ShareLink> =
        authenticated { token ->
            requireNotNull(remote.createShare(token, ShareRequestDto(scope.key, title.trim(), hidePrices)).toDomain())
        }

    override suspend fun revokeShare(token: String): Result<Unit> = authenticated { session -> remote.revokeShare(session, token) }

    private suspend fun token(): String = requireNotNull(settings.get(KEY_TOKEN)?.takeIf { it.isNotBlank() }) { "Non connecté" }

    private fun ShareDto.toDomain(): ShareLink? {
        val s = ShareScope.entries.find { it.key == scope } ?: return null
        return ShareLink(token, s, title, hidePrices, "$webOrigin/share/$token")
    }

    /** Runs [block] with the session token; signs out when the server says the session is over. */
    private suspend fun <T> authenticated(block: suspend (String) -> T): Result<T> {
        val token = attempt { token() }.getOrElse { return Result.failure(it) }
        val result = attempt { block(token) }
        val error = result.exceptionOrNull()
        val expired =
            error is SessionExpiredException ||
                error is ClientRequestException &&
                error.response.status == HttpStatusCode.Unauthorized
        if (!expired) return result
        if (settings.get(KEY_TOKEN) == token) logout()
        return Result.failure(SessionExpiredException())
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun <T> attempt(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private companion object {
        const val KEY_TOKEN = "account.token"
        const val KEY_EMAIL = "account.email"
        const val KEY_NAME = "account.name"
    }
}
