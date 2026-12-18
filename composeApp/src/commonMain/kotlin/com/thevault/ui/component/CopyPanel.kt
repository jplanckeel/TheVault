package com.thevault.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thevault.domain.model.Components
import com.thevault.domain.model.CopyDetails
import com.thevault.domain.model.Edition
import com.thevault.ui.theme.Vault
import com.thevault.ui.theme.VaultRadius
import kotlinx.datetime.LocalDate
import kotlin.math.abs

/**
 * Purchase of a copy, for the « Mon exemplaire » panel.
 *
 * @property price Price paid.
 * @property date Purchase date.
 * @property value Effective value.
 * @property indicative Whether [value] is only the indicative US price of an import.
 * @property addedAt Day the copy was added, shown as such when no purchase date was typed.
 */
data class CopyPurchase(
    val price: Double?,
    val date: LocalDate?,
    val value: Double?,
    val indicative: Boolean = false,
    val addedAt: LocalDate? = null,
)

/**
 * « Mon exemplaire » panel: paid (+ shipping), quote, latent gain, parts with their wear,
 * purchase line, storage, tags, loan and sale.
 *
 * @param details Copy details.
 * @param purchase Price, date and value.
 * @param onEditPrice Opens the price paid editor, null when it is not editable here.
 * @param onComponents Saves the parts after one was ticked, null when they are read-only.
 */
@Composable
fun CopyPanel(
    details: CopyDetails,
    purchase: CopyPurchase,
    onEditPrice: (() -> Unit)? = null,
    onComponents: ((Components) -> Unit)? = null,
) {
    val c = Vault.colors
    Panel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Engrave("Mon exemplaire", Modifier.weight(1f))
            ConditionTag(details.components)
        }
        CopyFigures(details.totalCost(purchase.price), purchase.value, details.shippingCost, purchase.indicative, onEditPrice)
        if (purchase.indicative) {
            Text(
                "Cote US indicative (import Gameye) : pas encore de cote PAL.",
                style = Vault.type.caption,
                color = c.inkMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        CopyParts(details.components, onComponents)
        val line =
            listOfNotNull(
                purchase.date?.let { "Acheté le ${formatLongDate(it)}" }
                    ?: purchase.addedAt?.let { "Ajouté le ${formatLongDate(it)}" },
                details.acquiredFrom,
                details.edition.takeIf { it != Edition.STANDARD }?.label,
            )
        if (line.isNotEmpty()) {
            Text(
                line.joinToString(" · ").uppercase(),
                style = Vault.type.monoTag,
                color = c.inkMuted,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        CopyFacts(details)
    }
}

@Composable
private fun CopyParts(
    components: Components,
    onComponents: ((Components) -> Unit)?,
) {
    val c = Vault.colors
    components.parts.takeIf { it.isNotEmpty() }?.let { parts ->
        Box(
            Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(c.line),
        )
        // Tickable parts carry their own 44 dp touch padding: pull them back onto the text edge.
        val editable = onComponents != null
        FlowRow(
            Modifier
                .padding(top = if (editable) 2.dp else 12.dp)
                .offset(x = if (editable) (-PART_PAD).dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(if (editable) 2.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (editable) 0.dp else 6.dp),
        ) {
            parts.forEach { part ->
                Part(part, onComponents?.let { save -> { save(components.toggled(part.slot)) } })
            }
        }
    }
}

@Composable
private fun CopyFacts(details: CopyDetails) {
    val c = Vault.colors
    val facts =
        listOfNotNull(
            details.location?.let { "Rangé : $it" },
            details.loanedTo?.let { who -> "Prêté à $who" + (details.loanDueAt?.let { " · retour le ${formatLongDate(it)}" } ?: "") },
            details.soldPrice?.let { p ->
                "Vendu ${formatEuro(p, decimals = 2)}" +
                    (details.soldAt?.let { " le ${formatLongDate(it)}" } ?: "")
            },
            details.productCode?.let { "Code $it" },
        )
    facts.forEach { Text(it, style = Vault.type.caption, color = c.ink, modifier = Modifier.padding(top = 6.dp)) }
    if (details.tags.isNotEmpty()) {
        FlowRow(
            Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            details.tags.forEach { TagPill(it) }
        }
    }
}

/**
 * Small recessed tag.
 *
 * @param text Tag.
 */
@Composable
fun TagPill(text: String) {
    Text(
        "#$text",
        style = Vault.type.monoTag,
        color = Vault.colors.inkMuted,
        modifier = Modifier.clip(VaultRadius.pill).background(Vault.colors.well).padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

@Composable
private fun CopyFigures(
    cost: Double?,
    value: Double?,
    shipping: Double?,
    indicative: Boolean,
    onEditPrice: (() -> Unit)?,
) {
    val c = Vault.colors
    Row(Modifier.padding(top = 14.dp)) {
        val paid = Modifier.weight(1f)
        Figure(
            if (shipping != null) "Payé + port" else "Payé",
            formatEuroOrDash(cost),
            onEditPrice?.let { paid.clickableNoRipple(onClickLabel = "Modifier le prix payé", pressedScale = 0.97f, onClick = it) } ?: paid,
            editable = onEditPrice != null,
        )
        Figure(
            // The copy's value: eBay quote, else the user's own figure (the quotes are below).
            if (indicative) "Cote US" else "Valeur",
            (
                if (indicative &&
                    value != null
                ) {
                    "≈ "
                } else {
                    ""
                }
            ) + formatEuroOrDash(value),
            Modifier.weight(1f),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FigureLabel("Plus-value")
            val gain = if (cost != null && value != null) value - cost else null
            when {
                gain == null -> Text("—", style = Vault.type.monoPrice, color = c.inkMuted)
                gain == 0.0 -> Text(formatEuro(0.0), style = Vault.type.monoPrice, color = c.ink)
                else -> PriceDelta(formatEuro(abs(gain)), gain > 0)
            }
        }
    }
}

@Composable
private fun Figure(
    label: String,
    value: String,
    modifier: Modifier,
    editable: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            FigureLabel(label, Modifier.weight(1f, fill = false))
            if (editable) Icon(Icons.Default.Edit, contentDescription = null, tint = Vault.colors.inkFaint, modifier = Modifier.size(14.dp))
        }
        Text(value, style = Vault.type.monoPrice, color = Vault.colors.ink)
    }
}

@Composable
private fun Part(
    part: CopyPart,
    onToggle: (() -> Unit)?,
) {
    val c = Vault.colors
    // Ink for the words (indigo stays for actions), the tick carries the state.
    val toggle =
        onToggle?.let { action ->
            Modifier
                .clip(VaultRadius.pill)
                .toggleable(part.present, role = Role.Checkbox, onValueChange = { action() })
                .heightIn(min = 44.dp)
                .padding(horizontal = PART_PAD.dp)
        } ?: Modifier
    Row(toggle, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(
            if (part.present) Icons.Default.Check else Icons.Default.Close,
            contentDescription = if (part.present) "Présent" else "Absent",
            tint = if (part.present) c.gain else c.inkFaint,
            modifier = Modifier.size(16.dp),
        )
        Text(part.name, style = Vault.type.label, color = if (part.present) c.ink else c.inkMuted)
        part.grade?.takeIf { part.present }?.let { Text(it.label, style = Vault.type.caption, color = Vault.colors.inkMuted) }
    }
}

private const val PART_PAD = 6

/** A figure label shrinks to fit its third of the panel rather than breaking mid-word at large font sizes. */
@Composable
private fun FigureLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        modifier,
        style = Vault.type.caption,
        color = Vault.colors.inkMuted,
        maxLines = 1,
        softWrap = false,
        autoSize =
            TextAutoSize.StepBased(
                minFontSize = (MIN_FIGURE_LABEL_SP / LocalDensity.current.fontScale).sp,
                maxFontSize = Vault.type.caption.fontSize,
            ),
    )
}

/** Smallest size, as rendered at 100 % font scale, a figure label may shrink to. */
private const val MIN_FIGURE_LABEL_SP = 11
