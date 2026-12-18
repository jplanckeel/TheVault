package com.thevault.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.thevault.ui.theme.Vault

/**
 * Market section of an item eBay has not been quoted for yet: says so in words, says when
 * a quote comes, and offers something to do meanwhile (look at the listings, type a value).
 *
 * @param search eBay search terms (title and platform), null to hide the listings link.
 * @param hasOwnValue Whether the user already typed a value for the copy.
 * @param onEstimate Opens the form on the value field, null to hide the action.
 */
@Composable
fun MarketEmptyState(
    search: String?,
    hasOwnValue: Boolean,
    onEstimate: (() -> Unit)?,
) {
    val uri = LocalUriHandler.current
    Panel(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Pas encore relevé sur eBay", style = Vault.type.bodyStrong, color = Vault.colors.ink)
            Text(
                "Le serveur relève chaque heure les annonces eBay France et Allemagne des objets synchronisés, " +
                    "les nouveaux en premier." +
                    if (hasOwnValue) " En attendant, ta valeur saisie est utilisée." else "",
                style = Vault.type.caption,
                color = Vault.colors.inkMuted,
            )
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                search?.let { terms ->
                    VaultButton(
                        "Voir les annonces eBay",
                        { uri.openUri(ebaySearchUrl(terms)) },
                        Modifier.fillMaxWidth(),
                        ButtonVariant.Secondary,
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                    )
                }
                if (onEstimate != null && !hasOwnValue) {
                    VaultButton("Saisir mon estimation", onEstimate, Modifier.fillMaxWidth(), ButtonVariant.Ghost)
                }
            }
        }
    }
}

/**
 * eBay France search URL for [terms], fixed-price listings first like the server's quotes.
 *
 * @param terms Search terms.
 * @return The search URL.
 */
fun ebaySearchUrl(terms: String): String = "https://www.ebay.fr/sch/i.html?_nkw=${encodeQuery(terms)}"

private fun encodeQuery(value: String): String =
    buildString {
        value.trim().encodeToByteArray().forEach { b ->
            val code = b.toInt() and BYTE_MASK
            val ch = code.toChar()
            when {
                code < ASCII_LIMIT && ch.isLetterOrDigit() || ch in "-_.~" -> append(ch)
                ch == ' ' -> append('+')
                else -> append('%').append(HEX[code shr NIBBLE]).append(HEX[code and LOW_NIBBLE])
            }
        }
    }

private const val HEX = "0123456789ABCDEF"
private const val BYTE_MASK = 0xFF
private const val ASCII_LIMIT = 128
private const val NIBBLE = 4
private const val LOW_NIBBLE = 0x0F
