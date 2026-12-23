package com.thevault.domain

import com.thevault.domain.model.BackupShrinkException
import com.thevault.domain.model.Components
import com.thevault.domain.model.CopyDetails
import com.thevault.domain.model.Game
import com.thevault.domain.model.ItemStatus
import com.thevault.domain.model.Region
import com.thevault.domain.model.SessionExpiredException
import com.thevault.domain.repository.SettingsRepository
import com.thevault.domain.usecase.AutoBackupResult
import com.thevault.domain.usecase.AutoBackupUseCase
import com.thevault.domain.usecase.BackupVaultUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AutoBackupTest {
    private class MemSettings : SettingsRepository {
        val values = MutableStateFlow<Map<String, String>>(emptyMap())

        override fun observe(key: String) = values.map { it[key] }

        override suspend fun get(key: String) = values.value[key]

        override suspend fun set(
            key: String,
            value: String,
        ) {
            values.value = values.value + (key to value)
        }
    }

    private val game = Game("g", "Zelda", "GameCube", "Action", 2003, Region.PAL, CopyDetails(Components.CIB), status = ItemStatus.OWNED)
    private val games = FakeGames().apply { items.value = mapOf("g" to game) }
    private val vault = FakeVault()
    private val settings = MemSettings()
    private val auto =
        AutoBackupUseCase(BackupVaultUseCase(games, FakeConsoles(), FakeAccessories(), FakeSets(), vault), vault, settings)

    @Test
    fun savesOnlyWhenTheCollectionChanged() =
        runTest {
            assertEquals(AutoBackupResult.SAVED, auto(mapOf("g" to 30.0)))
            assertEquals(AutoBackupResult.UNCHANGED, auto(mapOf("g" to 31.0)))
            games.items.value = mapOf("g" to game.copy(purchasePrice = 12.0))
            assertEquals(AutoBackupResult.SAVED, auto(emptyMap()))
            assertEquals(2, vault.uploads)
            assertEquals("SAVED", settings.get(AutoBackupUseCase.KEY_STATUS))
        }

    @Test
    fun skipsWhenTurnedOffOrEmpty() =
        runTest {
            settings.set(AutoBackupUseCase.KEY_ENABLED, AutoBackupUseCase.OFF)
            assertEquals(AutoBackupResult.SKIPPED, auto(emptyMap()))
            settings.set(AutoBackupUseCase.KEY_ENABLED, "1")
            games.items.value = emptyMap()
            assertEquals(AutoBackupResult.SKIPPED, auto(emptyMap()))
            assertEquals(0, vault.uploads)
        }

    @Test
    fun reportsWhatNeedsTheUserAndRetriesTheRest() =
        runTest {
            vault.uploadError = BackupShrinkException(467, 1)
            assertEquals(AutoBackupResult.NEEDS_CONFIRMATION, auto(emptyMap()))
            vault.uploadError = IllegalStateException("offline")
            assertEquals(AutoBackupResult.FAILED, auto(emptyMap()))
            vault.uploadError = null
            vault.renewal = Result.failure(SessionExpiredException())
            assertEquals(AutoBackupResult.SESSION_EXPIRED, auto(emptyMap()))
            // An older server without the route: the backup is still sent.
            vault.renewal = Result.failure(IllegalStateException("404"))
            assertEquals(AutoBackupResult.SAVED, auto(emptyMap()))
        }
}
