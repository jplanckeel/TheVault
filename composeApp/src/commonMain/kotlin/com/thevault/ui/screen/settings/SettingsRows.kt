package com.thevault.ui.screen.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.thevault.ui.component.Panel
import com.thevault.ui.theme.Vault

/** Heading of a group of settings (« Mon coffre », « Mes données », « Affichage »). */
@Composable
internal fun GroupTitle(text: String) {
    Text(text, style = Vault.type.displayM, color = Vault.colors.ink, modifier = Modifier.padding(top = 12.dp))
}

/**
 * A whole panel that opens another screen: title, one line of description and a chevron.
 *
 * @param title Title.
 * @param description What the screen holds.
 * @param onClick Opens it.
 */
@Composable
internal fun NavRow(
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Panel(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Vault.type.bodyStrong, color = Vault.colors.ink)
                Text(description, style = Vault.type.caption, color = Vault.colors.inkMuted, modifier = Modifier.padding(top = 4.dp))
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Vault.colors.inkMuted)
        }
    }
}

/**
 * A setting that is on or off, with its state visible as a switch.
 *
 * @param title Title.
 * @param description What it does.
 * @param checked Current state.
 * @param onChange New state.
 */
@Composable
internal fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val c = Vault.colors
    Panel(Modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = 44.dp).toggleable(checked, role = Role.Switch, onValueChange = onChange),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = Vault.type.bodyStrong, color = c.ink)
                Text(description, style = Vault.type.caption, color = c.inkMuted, modifier = Modifier.padding(top = 4.dp))
            }
            Switch(
                checked,
                onCheckedChange = null,
                colors =
                    SwitchDefaults.colors(
                        checkedTrackColor = c.indigo,
                        checkedThumbColor = c.onIndigo,
                        uncheckedTrackColor = c.well,
                        uncheckedThumbColor = c.inkMuted,
                        uncheckedBorderColor = c.line,
                    ),
            )
        }
    }
}
