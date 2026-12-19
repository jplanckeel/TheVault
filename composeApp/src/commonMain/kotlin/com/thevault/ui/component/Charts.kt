@file:Suppress("MagicNumber") // Design tokens and geometry of the console mockups.

package com.thevault.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thevault.ui.theme.Vault

/**
 * Sparkline drawn on a recessed « screen »: baseline, three ticks, indigo line and a red
 * square on the last point. Draws nothing with fewer than two points.
 *
 * @param points Values, oldest first.
 * @param modifier Modifier.
 * @param height Chart height.
 * @param description Accessibility description.
 * @param positions Horizontal position (0 to 1) of each point; evenly spaced when empty.
 */
@Composable
fun Sparkline(
    points: List<Double>,
    modifier: Modifier = Modifier,
    height: Dp = 72.dp,
    description: String = "Évolution de la valeur",
    positions: List<Float> = emptyList(),
) {
    val line = Vault.colors.indigoInk
    val base = Vault.colors.line
    val tip = Vault.colors.ink
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        val w = size.width
        val h = size.height
        drawLine(base, Offset(0f, h - 0.5f), Offset(w, h - 0.5f), strokeWidth = 1.dp.toPx())
        for (i in 1 until TICKS) drawLine(base, Offset(w * i / TICKS, h - 6.dp.toPx()), Offset(w * i / TICKS, h), strokeWidth = 1.dp.toPx())
        if (points.size < 2) return@Canvas
        val pad = 6.dp.toPx()
        val min = points.min()
        val span = points.max() - min
        val xs = positions.takeIf { it.size == points.size } ?: points.indices.map { it.toFloat() / (points.size - 1) }
        val coords =
            points.mapIndexed { i, p ->
                // A flat history sits mid-height: drawn at the bottom it would read as a fall.
                val y = if (span > 0.0) 1 - (p - min) / span else FLAT
                Offset(pad + xs[i] * (w - 2 * pad), (pad + y * (h - 2 * pad)).toFloat())
            }
        val path = Path().apply { coords.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
        drawPath(path, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        val last = coords.last()
        val r = 4.dp.toPx()
        drawRoundRect(
            tip,
            Offset(last.x - r, last.y - r),
            Size(2 * r, 2 * r),
            androidx.compose.ui.geometry
                .CornerRadius(r),
        )
    }
}

private const val TICKS = 4
private const val FLAT = 0.5
