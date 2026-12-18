package com.thevault.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.thevault.ui.theme.Vault
import com.thevault.ui.theme.VaultRadius

/**
 * Status of the item as a recessed pill at the top of a detail page; tapping it changes it.
 *
 * @param label Status label.
 * @param onClick Opens the status picker.
 */
@Composable
fun StatusPill(
    label: String,
    onClick: () -> Unit,
) {
    val c = Vault.colors
    Row(
        Modifier
            .clickableNoRipple(onClickLabel = "Changer le statut", pressedScale = 0.96f, onClick = onClick)
            .clip(VaultRadius.pill)
            .background(c.well)
            .heightIn(min = 36.dp)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label.uppercase(), style = Vault.type.monoTag, color = c.ink, maxLines = 1)
        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(20.dp))
    }
}

/**
 * Camera key on a cover, opening the photo menu of the copy.
 *
 * @param hasPhoto Whether the cover is already the user's photo.
 * @param entries Photo menu entries (take, pick, remove).
 * @param modifier Modifier (placement on the cover).
 */
@Composable
fun CoverPhotoKey(
    hasPhoto: Boolean,
    entries: List<MenuEntry>,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        KeyButton(Icons.Default.PhotoCamera, if (hasPhoto) "Changer ma photo" else "Ajouter ma photo", { open = true })
        VaultMenu(open, { open = false }, entries)
    }
}

/**
 * Asks for the price paid; an empty field clears it (unknown is shown as « — »).
 *
 * @param current Current price, null when unknown.
 * @param onSave Called with the new price, null to clear it.
 * @param onDismiss Dismiss callback.
 */
@Composable
fun PricePaidDialog(
    current: Double?,
    onSave: (Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(current?.let(::plainAmount).orEmpty()) }
    val amount =
        text
            .trim()
            .replace(',', '.')
            .replace(" ", "")
            .toDoubleOrNull()
    val valid = text.isBlank() || amount != null && amount >= 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Prix payé", style = Vault.type.displayM) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VaultTextField(
                    "Montant, hors frais de port",
                    text,
                    { text = it },
                    placeholder = "Inconnu",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    suffix = "€",
                )
                if (!valid) Text("Saisis un montant, par exemple 25 ou 12,50.", style = Vault.type.caption, color = Vault.colors.loss)
            }
        },
        confirmButton = {
            VaultButton("Enregistrer", { onSave(if (text.isBlank()) null else amount) }, size = ButtonSize.Small, enabled = valid)
        },
        dismissButton = { VaultButton("Annuler", onDismiss, variant = ButtonVariant.Ghost, size = ButtonSize.Small) },
        containerColor = Vault.colors.panel,
        titleContentColor = Vault.colors.ink,
        shape = VaultRadius.lg,
    )
}

private fun plainAmount(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString().replace('.', ',')
