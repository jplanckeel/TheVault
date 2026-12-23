package com.thevault.ui.screen.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thevault.ui.component.VaultChip
import com.thevault.ui.theme.Vault

/**
 * Switch of the daily backup, and what blocks it.
 *
 * @param viewModel Screen ViewModel.
 */
@Composable
internal fun AutoBackupSetting(viewModel: CloudViewModel) {
    val enabled by viewModel.autoBackup.collectAsState()
    val blocked by viewModel.autoBackupBlocked.collectAsState()
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VaultChip("Sauvegarde automatique", enabled, viewModel::toggleAutoBackup)
        Text(
            when {
                !enabled -> "Désactivée : pense à sauvegarder toi-même."
                blocked ->
                    "En attente : ce téléphone a bien moins d'objets que ta sauvegarde. " +
                        "Restaure-la, ou touche « Sauvegarder » pour la remplacer."
                else -> "Une fois par jour, si ta collection a changé."
            },
            style = Vault.type.caption,
            color = if (enabled && blocked) Vault.colors.ink else Vault.colors.inkMuted,
        )
    }
}
