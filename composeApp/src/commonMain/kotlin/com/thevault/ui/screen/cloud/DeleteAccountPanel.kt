package com.thevault.ui.screen.cloud

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thevault.ui.component.ButtonSize
import com.thevault.ui.component.ButtonVariant
import com.thevault.ui.component.Engrave
import com.thevault.ui.component.Panel
import com.thevault.ui.component.VaultButton
import com.thevault.ui.theme.Vault
import com.thevault.ui.theme.VaultRadius

/**
 * Deletion of the account, confirmed with the password.
 *
 * @param enabled Whether a request may start.
 * @param onDelete Deletes the account with the typed password.
 */
@Composable
internal fun DeleteAccountPanel(
    enabled: Boolean,
    onDelete: (String) -> Unit,
) {
    var asking by remember { mutableStateOf(false) }
    Panel(Modifier.fillMaxWidth()) {
        Engrave("Supprimer le compte")
        Text(
            "Efface du serveur ton compte, tes sauvegardes et tes liens de partage. Ta collection reste sur ce téléphone.",
            style = Vault.type.caption,
            color = Vault.colors.inkMuted,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        VaultButton("Supprimer mon compte", { asking = true }, variant = ButtonVariant.Ghost, size = ButtonSize.Small, enabled = enabled)
    }
    if (asking) {
        DeleteAccountDialog(
            onConfirm = {
                asking = false
                onDelete(it)
            },
            onDismiss = { asking = false },
        )
    }
}

@Composable
private fun DeleteAccountDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    val c = Vault.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Supprimer ton compte ?", style = Vault.type.displayM) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("C'est définitif : les sauvegardes du serveur ne pourront pas être récupérées.", style = Vault.type.body)
                PasswordField(password) { password = it }
            }
        },
        confirmButton = {
            VaultButton(
                "Supprimer",
                { onConfirm(password) },
                variant = ButtonVariant.Danger,
                size = ButtonSize.Small,
                enabled = password.isNotBlank(),
            )
        },
        dismissButton = { VaultButton("Annuler", onDismiss, variant = ButtonVariant.Ghost, size = ButtonSize.Small) },
        containerColor = c.panel,
        titleContentColor = c.ink,
        textContentColor = c.inkMuted,
        shape = VaultRadius.lg,
    )
}
