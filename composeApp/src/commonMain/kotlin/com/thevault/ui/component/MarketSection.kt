package com.thevault.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thevault.domain.model.PriceGrade
import com.thevault.domain.model.PricePoint
import com.thevault.domain.model.PriceQuote
import com.thevault.ui.theme.Vault
import kotlin.time.Clock

/**
 * « Cote » section of a detail: one segment per grade with its median, then the history
 * chart of the selected grade (period chips, selected day, low / high / current range).
 *
 * @param quotes Quotes of the item.
 * @param selected Selected grade.
 * @param history Price history.
 * @param onSelect Grade callback.
 * @param usPrice Indicative US price of the import, shown apart.
 * @param reference Dashed reference drawn on the chart (price paid, wishlist target).
 * @param search eBay search terms for « Voir les annonces eBay » when there is no quote yet.
 * @param hasOwnValue Whether the user typed a value, used while there is no quote.
 * @param onEstimate Opens the form to type a value, offered while there is no quote.
 */
@Suppress("LongParameterList")
@Composable
fun ColumnScope.MarketSection(
    quotes: List<PriceQuote>,
    selected: PriceGrade,
    history: List<PricePoint>,
    onSelect: (PriceGrade) -> Unit,
    usPrice: Double? = null,
    reference: ChartReference? = null,
    search: String? = null,
    hasOwnValue: Boolean = false,
    onEstimate: (() -> Unit)? = null,
) {
    val c = Vault.colors
    val latest = quotes.maxOfOrNull { it.scrapedAt } ?: history.maxOfOrNull { it.at }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Engrave("Combien il vaut")
            Text("Cote", style = Vault.type.displayM, color = c.ink)
        }
        if (latest != null) {
            SourceBadge("eBay", updated = formatAge(Clock.System.now() - latest))
        } else {
            SourceBadge("eBay", updated = "aucun relevé", stale = true)
        }
    }
    if (usPrice != null) {
        Text(
            "Cote US indicative (import Gameye) : ${formatEuro(usPrice, decimals = 2)} — prix américain, pas une cote PAL.",
            style = Vault.type.caption,
            color = c.inkMuted,
        )
    }
    if (quotes.isEmpty() && history.isEmpty()) {
        MarketEmptyState(search, hasOwnValue, onEstimate)
        return
    }
    val grades = PriceGrade.entries
    SegmentedControl(
        grades.map { g -> Segment(g.label, formatEuroOrDash(quotes.find { it.grade == g }?.median)) },
        grades.indexOf(selected),
        { onSelect(grades[it]) },
        large = true,
    )
    QuotePanel(quotes.find { it.grade == selected }, selected, history, reference)
}

@Composable
private fun QuotePanel(
    quote: PriceQuote?,
    grade: PriceGrade,
    history: List<PricePoint>,
    reference: ChartReference?,
) {
    var period by remember { mutableStateOf(QuotePeriod.OneYear) }
    var pick by remember(grade, period, history) { mutableStateOf<Int?>(null) }
    val model = remember(history, grade, period, reference) { priceChartModel(history, grade, period, Clock.System.now(), reference) }
    Panel(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val index = model?.let { pick ?: it.points.lastIndex }
            QuoteHeadline(model, index, quote)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                QuotePeriod.entries.forEach { p -> VaultChip(p.label, p == period, { period = p }) }
            }
            if (model != null && index != null) {
                PriceChart(model, index, { pick = it }, reference = reference)
            } else {
                Text(
                    "Historique en cours de constitution : la courbe apparaît après deux relevés eBay.",
                    style = Vault.type.caption,
                    color = Vault.colors.inkMuted,
                )
            }
            HorizontalDivider(color = Vault.colors.line)
            QuoteStats(model, quote)
        }
    }
}

@Composable
private fun QuoteHeadline(
    model: PriceChartModel?,
    index: Int?,
    quote: PriceQuote?,
) {
    val c = Vault.colors
    val point = index?.let { model?.points?.get(it) }
    val current = model == null || index == model.points.lastIndex
    val caption =
        when {
            point == null -> "Cote actuelle"
            current -> "Cote actuelle · ${formatDate(point.day)}"
            else -> "Cote au ${formatDate(point.day)}"
        }
    val value = if (current && quote != null) quote.median else point?.value
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(caption, style = Vault.type.small, color = c.inkMuted)
            Text(formatEuroOrDash(value), style = Vault.type.displayXl.copy(fontSize = 32.sp, lineHeight = 36.sp), color = c.ink)
        }
        if (model != null) {
            PriceDelta(formatWholePercent(model.deltaPercent), model.deltaPercent >= 0, period = model.caption, pill = true)
        }
    }
}

@Composable
private fun QuoteStats(
    model: PriceChartModel?,
    quote: PriceQuote?,
) {
    val range = quote?.let { "${formatEuro(it.min)}–${formatEuro(it.max)}" }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Stat("Plus bas", formatEuroOrDash(model?.min), Modifier.weight(1f))
        Stat("Plus haut", formatEuroOrDash(model?.max), Modifier.weight(1f))
        Stat("Fourchette actuelle", range ?: "—", Modifier.weight(1f))
    }
    quote?.let { q ->
        Text(
            "Médiane de ${q.samples} annonces eBay en état ${q.grade.label}.",
            style = Vault.type.caption,
            color = Vault.colors.inkMuted,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun Stat(
    label: String,
    value: String,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = Vault.type.small, color = Vault.colors.inkMuted, maxLines = 1)
        Text(value, style = Vault.type.monoPrice, color = Vault.colors.ink, maxLines = 1)
    }
}
