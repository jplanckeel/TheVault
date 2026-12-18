@file:Suppress("MagicNumber") // Geometry of the « Cote » chart of the console mockups.

package com.thevault.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thevault.ui.theme.Vault
import com.thevault.ui.theme.cappedScale
import kotlinx.datetime.LocalDate
import kotlin.math.roundToInt

/**
 * « Cote » chart of the console mockups: value grid, indigo area and line, optional dashed
 * reference (« Payé », « Cible ») and a selected day marked by a rule and a ring. Tapping or
 * dragging across the chart selects the nearest day.
 *
 * @param model Chart data.
 * @param selected Index of the selected point.
 * @param onSelect Callback with the index of the touched point.
 * @param modifier Modifier.
 * @param reference Optional dashed reference line.
 */
@Composable
fun PriceChart(
    model: PriceChartModel,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    reference: ChartReference? = null,
) {
    val measurer = rememberTextMeasurer()
    val c = Vault.colors
    val palette = ChartPalette(c.line, c.inkFaint, c.inkMuted, c.indigoInk, c.indigoSoft, c.panel)
    val axisStyle =
        Vault.type.monoTag
            .copy(color = c.inkFaint)
            .cappedScale()
    val refStyle =
        Vault.type.small
            .copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c.inkMuted)
            .cappedScale()
    val gutters = rememberGutters(model, measurer, axisStyle)
    val n = model.points.size
    Canvas(
        modifier
            .fillMaxWidth()
            .height(190.dp)
            .semantics { contentDescription = chartDescription(model) }
            .chartGestures(model, gutters, onSelect),
    ) {
        val frame = ChartFrame(gutters.left, size.width - gutters.right, 10.dp.toPx(), size.height - gutters.bottom, model)
        drawGrid(frame, model, measurer, axisStyle, palette)
        reference?.let { drawReference(frame, it, measurer, refStyle, palette) }
        drawSeries(frame, model, palette)
        drawSelection(frame, model, selected.coerceIn(0, n - 1), palette)
        drawDays(frame, model, measurer, axisStyle)
    }
}

/** Tapping or dragging across the plot selects the nearest day. */
private fun Modifier.chartGestures(
    model: PriceChartModel,
    gutters: Gutters,
    onSelect: (Int) -> Unit,
): Modifier {
    val n = model.points.size
    return pointerInput(model, gutters) {
        detectTapGestures { onSelect(nearestIndex(it.x, gutters.left, size.width - gutters.right, n)) }
    }.pointerInput(model, gutters) {
        detectHorizontalDragGestures { change, _ ->
            onSelect(nearestIndex(change.position.x, gutters.left, size.width - gutters.right, n))
        }
    }
}

/** Plot margins in pixels: at least the design ones, wider when the axis labels need it. */
private data class Gutters(
    val left: Float,
    val right: Float,
    val bottom: Float,
)

/** Measures the value and day labels once per model and style, so large text is never cut. */
@Composable
private fun rememberGutters(
    model: PriceChartModel,
    measurer: TextMeasurer,
    style: TextStyle,
): Gutters {
    val density = LocalDensity.current
    return remember(model, style, density) {
        with(density) {
            val widest = model.ticks.maxOfOrNull { measurer.measure(it.roundToInt().toString(), style).size.width } ?: 0
            val labelHeight = measurer.measure("0", style).size.height
            Gutters(
                left = maxOf(LEFT_DP.dp.toPx(), widest + AXIS_GAP_DP.dp.toPx()),
                right = RIGHT_DP.dp.toPx(),
                bottom = maxOf(BOTTOM_DP.dp.toPx(), labelHeight + DAY_OFFSET_DP.dp.toPx()),
            )
        }
    }
}

/** Colors of the chart, read once from the theme. */
private data class ChartPalette(
    val grid: Color,
    val faint: Color,
    val muted: Color,
    val line: Color,
    val area: Color,
    val panel: Color,
)

/** Plot area in pixels and the mapping of values to it. */
private class ChartFrame(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    private val model: PriceChartModel,
) {
    fun x(i: Int): Float = left + i * (right - left) / (model.points.size - 1)

    fun y(v: Double): Float = (bottom - (v - model.low) / (model.high - model.low) * (bottom - top)).toFloat()
}

private fun DrawScope.drawGrid(
    f: ChartFrame,
    model: PriceChartModel,
    measurer: TextMeasurer,
    style: TextStyle,
    p: ChartPalette,
) {
    model.ticks.forEach { v ->
        val y = f.y(v)
        drawLine(p.grid, Offset(f.left, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        val text = measurer.measure(v.roundToInt().toString(), style)
        drawText(text, topLeft = Offset(f.left - 6.dp.toPx() - text.size.width, y - text.size.height / 2f))
    }
}

private fun DrawScope.drawReference(
    f: ChartFrame,
    ref: ChartReference,
    measurer: TextMeasurer,
    style: TextStyle,
    p: ChartPalette,
) {
    val y = f.y(ref.amount)
    val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))
    drawLine(p.muted, Offset(f.left, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx(), pathEffect = dash)
    val text = measurer.measure("${ref.label} ${formatEuro(ref.amount)}", style)
    val pad = 4.dp.toPx()
    val origin = Offset(size.width - text.size.width - 2 * pad, y - text.size.height - 2.dp.toPx())
    drawRoundRect(p.panel, origin, Size(text.size.width + 2 * pad, text.size.height.toFloat()), CornerRadius(pad))
    drawText(text, topLeft = Offset(origin.x + pad, origin.y))
}

private fun DrawScope.drawSeries(
    f: ChartFrame,
    model: PriceChartModel,
    p: ChartPalette,
) {
    val coords = model.points.mapIndexed { i, pt -> Offset(f.x(i), f.y(pt.value)) }
    val line = Path().apply { coords.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
    val area =
        Path().apply {
            addPath(line)
            lineTo(coords.last().x, f.bottom)
            lineTo(coords.first().x, f.bottom)
            close()
        }
    drawPath(area, p.area)
    drawPath(line, p.line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawSelection(
    f: ChartFrame,
    model: PriceChartModel,
    index: Int,
    p: ChartPalette,
) {
    val at = Offset(f.x(index), f.y(model.points[index].value))
    drawLine(p.faint, Offset(at.x, f.top - 4.dp.toPx()), Offset(at.x, f.bottom), strokeWidth = 1.dp.toPx())
    drawCircle(p.panel, 6.dp.toPx(), at)
    drawCircle(p.line, 6.dp.toPx(), at, style = Stroke(3.dp.toPx()))
}

private fun DrawScope.drawDays(
    f: ChartFrame,
    model: PriceChartModel,
    measurer: TextMeasurer,
    style: TextStyle,
) {
    val last = model.points.lastIndex
    val long =
        model.points
            .first()
            .day
            .daysUntil(model.points.last().day) > LONG_SPAN_DAYS
    val every = (last / X_LABELS).coerceAtLeast(1)
    for (i in (last downTo 0 step every).take(X_LABELS + 1)) {
        val text = measurer.measure(axisDay(model.points[i].day, long), style)
        val x = (f.x(i) - text.size.width / 2f).coerceIn(f.left - 8.dp.toPx(), size.width - text.size.width)
        drawText(text, topLeft = Offset(x, f.bottom + 8.dp.toPx()))
    }
}

/** Day label of the x axis: « nov. 26 » over long spans, « 12 nov. » otherwise. */
internal fun axisDay(
    day: LocalDate,
    long: Boolean,
): String = if (long) "${frenchMonths[day.month.ordinal]} ${day.year % 100}" else "${day.day} ${frenchMonths[day.month.ordinal]}"

/** Index of the point nearest to [x] among [count] points spread over [left]..[right]. */
internal fun nearestIndex(
    x: Float,
    left: Float,
    right: Float,
    count: Int,
): Int = ((x - left) / (right - left) * (count - 1)).roundToInt().coerceIn(0, count - 1)

private fun LocalDate.daysUntil(other: LocalDate): Long = other.toEpochDays() - toEpochDays()

private fun chartDescription(model: PriceChartModel): String =
    "Évolution de la cote ${model.caption} : de ${formatEuro(model.points.first().value)} à ${formatEuro(model.points.last().value)}"

private const val LEFT_DP = 40
private const val RIGHT_DP = 6
private const val BOTTOM_DP = 24

/** Space between a value label and the plot (the label is drawn 6 dp left of it). */
private const val AXIS_GAP_DP = 8

/** Space below the plot for a day label (drawn 8 dp under it) plus 2 dp of air. */
private const val DAY_OFFSET_DP = 10
private const val X_LABELS = 3
private const val LONG_SPAN_DAYS = 60
