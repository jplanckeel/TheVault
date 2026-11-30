@file:Suppress("MagicNumber") // Periods and round steps of the « Cote » chart.

package com.thevault.ui.component

import com.thevault.domain.model.CopyDetails
import com.thevault.domain.model.ItemStatus
import com.thevault.domain.model.PriceGrade
import com.thevault.domain.model.PricePoint
import com.thevault.domain.model.priceGrade
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Period shown by the « Cote » chart.
 *
 * @property label Chip label.
 * @property caption Caption of the change over the whole period.
 * @property days Length of the period in days.
 */
enum class QuotePeriod(
    val label: String,
    val caption: String,
    val days: Int,
) {
    /** Last six months. */
    SixMonths("6 mois", "sur 6 mois", 183),

    /** Last year. */
    OneYear("1 an", "sur 1 an", 365),

    /** Last two years. */
    TwoYears("2 ans", "sur 2 ans", 730),
}

/**
 * Horizontal reference drawn across the chart (« Payé 120 € », « Cible 80 € »).
 *
 * @property label Label shown at the right end of the dashed line.
 * @property amount Amount in euros.
 */
data class ChartReference(
    val label: String,
    val amount: Double,
)

/**
 * Reference line of an item's chart: the wishlist target of a wanted item, otherwise the
 * price paid when [grade] is the grade of the copy; null when unknown.
 *
 * @param status Status of the item.
 * @param details Copy details.
 * @param purchasePrice Price paid.
 * @param grade Grade shown on the chart.
 */
fun chartReference(
    status: ItemStatus,
    details: CopyDetails,
    purchasePrice: Double?,
    grade: PriceGrade,
): ChartReference? =
    if (status == ItemStatus.WISHLIST) {
        details.wish.maxPrice?.let { ChartReference("Cible", it) }
    } else {
        purchasePrice?.takeIf { it > 0 && details.components.priceGrade == grade }?.let { ChartReference("Payé", it) }
    }

/**
 * One day of the chart: the last median known that day.
 *
 * @property day Day.
 * @property value Median in euros.
 */
data class ChartPoint(
    val day: LocalDate,
    val value: Double,
)

/**
 * Everything the « Cote » chart draws, computed from the price history of one grade.
 *
 * @property points Days, oldest first (at least two).
 * @property ticks Values of the horizontal grid lines, lowest first.
 * @property low Bottom of the value axis.
 * @property high Top of the value axis.
 * @property deltaPercent Change between the first and the last point, in percent.
 * @property caption Period of [deltaPercent] (« sur 1 an », « depuis le 12 oct. 2026 »).
 */
data class PriceChartModel(
    val points: List<ChartPoint>,
    val ticks: List<Double>,
    val low: Double,
    val high: Double,
    val deltaPercent: Double,
    val caption: String,
) {
    /** Lowest median over the period. */
    val min: Double get() = points.minOf { it.value }

    /** Highest median over the period. */
    val max: Double get() = points.maxOf { it.value }
}

/**
 * Builds the chart of [grade] over [period] ending at [now]; null with fewer than two days of
 * history (nothing is invented to fill the gap).
 *
 * @param history Price history, any order.
 * @param grade Grade shown.
 * @param period Period shown.
 * @param now Current instant.
 * @param reference Optional reference kept inside the value axis.
 */
fun priceChartModel(
    history: List<PricePoint>,
    grade: PriceGrade,
    period: QuotePeriod,
    now: Instant,
    reference: ChartReference? = null,
): PriceChartModel? {
    val start = now - period.days.days
    val points =
        history
            .filter { it.grade == grade && it.at >= start && it.at <= now }
            .sortedBy { it.at }
            .groupBy { it.at.toLocalDateTime(TimeZone.UTC).date }
            .map { (day, list) -> ChartPoint(day, list.last().median) }
    if (points.size < 2) return null
    val values = points.map { it.value } + listOfNotNull(reference?.amount)
    val (low, high, ticks) = niceAxis(values.min(), values.max())
    val first = points.first().value
    val delta = if (first > 0) (points.last().value - first) / first * PERCENT else 0.0
    val coversPeriod = points.first().day <= (start + COVERAGE_SLACK.days).toLocalDateTime(TimeZone.UTC).date
    val caption = if (coversPeriod) period.caption else "depuis le ${formatDate(points.first().day)}"
    return PriceChartModel(points, ticks, low, high, delta, caption)
}

/**
 * Round axis around [min]..[max]: three to four steps of 1, 2, 2.5 or 5 × 10ⁿ.
 *
 * @return Bottom, top and grid values.
 */
internal fun niceAxis(
    min: Double,
    max: Double,
): Triple<Double, Double, List<Double>> {
    val raw = ((max - min) / AXIS_STEPS).takeIf { it > 0 } ?: (max.takeIf { it > 0 } ?: 1.0) / AXIS_STEPS
    val magnitude = 10.0.pow(floor(log10(raw)))
    val step = NICE_STEPS.map { it * magnitude }.first { it >= raw }
    val low = floor(min / step) * step
    val high = (ceil(max / step) * step).takeIf { it > low } ?: low + step
    val count = ((high - low) / step).toInt()
    return Triple(low, high, (0..count).map { low + it * step })
}

private const val PERCENT = 100.0
private const val AXIS_STEPS = 3
private const val COVERAGE_SLACK = 15
private val NICE_STEPS = listOf(1.0, 2.0, 2.5, 5.0, 10.0)
