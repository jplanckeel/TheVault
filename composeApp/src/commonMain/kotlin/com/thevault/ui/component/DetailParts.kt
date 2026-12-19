package com.thevault.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thevault.domain.model.PriceGrade
import com.thevault.domain.model.Region
import com.thevault.ui.theme.Vault

/**
 * Detail top bar: back key, centered mono caption and a « ··· » menu.
 *
 * @param onBack Back callback.
 * @param caption Centered caption.
 * @param menu Menu entries.
 * @param onCaption Makes the caption a status pill opening the status picker.
 */
@Composable
fun DetailTopBar(
    onBack: () -> Unit,
    caption: String,
    menu: List<MenuEntry>,
    onCaption: (() -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        KeyButton(Icons.AutoMirrored.Filled.ArrowBack, "Retour", onBack)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (onCaption != null) {
                StatusPill(caption, onCaption)
            } else {
                Text(caption.uppercase(), style = Vault.type.monoTag, color = Vault.colors.inkFaint, textAlign = TextAlign.Center)
            }
        }
        Box {
            KeyButton(Icons.Default.MoreHoriz, "Plus d'actions", { open = true })
            VaultMenu(open, { open = false }, menu)
        }
    }
}

/**
 * Detail header: large cover, platform tag, title, credits and source.
 *
 * @param title Title.
 * @param platform Platform.
 * @param region Region.
 * @param variant Region variant.
 * @param coverUrl Cover URL.
 * @param credits Credits line.
 * @param fromIgdb Shows « Fiche IGDB ».
 * @param photoMenu Photo entries behind the camera key on the cover, empty to hide it.
 * @param hasPhoto Whether the cover is the user's photo.
 */
@Suppress("LongParameterList")
@Composable
fun DetailHeader(
    title: String,
    platform: String,
    region: Region?,
    variant: String?,
    coverUrl: String?,
    credits: String,
    fromIgdb: Boolean,
    photoMenu: List<MenuEntry> = emptyList(),
    hasPhoto: Boolean = false,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(132.dp)) {
            GameCover(coverUrl, title, platform, Modifier.width(132.dp), CoverSize.L)
            CoverPhotoKey(hasPhoto, photoMenu, Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PlatformTag(platform, region = region, variant = variant)
            val style =
                if (title.length >
                    LONG_TITLE
                ) {
                    Vault.type.displayM.copy(fontSize = 21.sp, lineHeight = 25.sp)
                } else {
                    Vault.type.displayL
                }
            Text(title, style = style, color = Vault.colors.ink)
            if (credits.isNotBlank()) Text(credits, style = Vault.type.caption, color = Vault.colors.inkMuted)
            if (fromIgdb) SourceBadge("Fiche IGDB")
        }
    }
}

/** Label of a price grade. */
val PriceGrade.label: String
    get() =
        when (this) {
            PriceGrade.LOOSE -> "Loose"
            PriceGrade.CIB -> "Complet"
            PriceGrade.NEW -> "Neuf"
        }

private const val LONG_TITLE = 28

/**
 * Bottom of a detail page. Status, price, parts and photo change in place, so one button is left
 * for the rest of the sheet; a wish also gets « Je l'ai ! ».
 *
 * @param wish Whether the item is on the wishlist.
 * @param onOwned Marks the wish as owned.
 * @param onEdit Opens the form.
 */
@Composable
internal fun DetailButtons(
    wish: Boolean,
    onOwned: () -> Unit,
    onEdit: () -> Unit,
) {
    if (wish) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VaultButton("Modifier la fiche", onEdit, Modifier.weight(1f), ButtonVariant.Secondary)
            VaultButton("Je l'ai !", onOwned, Modifier.weight(1f))
        }
    } else {
        VaultButton("Modifier la fiche", onEdit, Modifier.fillMaxWidth(), ButtonVariant.Secondary)
    }
}
