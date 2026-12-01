package io.github.wouter075.zwerk.ui.radar

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wouter075.zwerk.domain.RainPoint
import io.github.wouter075.zwerk.ui.common.DUTCH
import io.github.wouter075.zwerk.ui.common.formatClock
import io.github.wouter075.zwerk.ui.theme.RainBlue
import java.time.Instant
import kotlin.math.max

/** Drempels zoals op de bekende buienradars: licht, matig en zwaar (mm/u). */
internal val RAIN_GUIDES = listOf(0.5f to "licht", 2f to "matig", 5f to "zwaar")

/**
 * Staafgrafiek van de verwachte neerslag (mm/u) per 5 minuten voor de komende 2 uur.
 * [highlight] markeert de tijd die op de kaart getoond wordt.
 */
@Composable
fun RainChart(
    points: List<RainPoint>,
    modifier: Modifier = Modifier,
    highlight: Instant? = null,
) {
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val highlightColor = MaterialTheme.colorScheme.primary
    val labelStyle = TextStyle(fontSize = 11.sp, color = labelColor)

    Canvas(
        modifier = modifier.semantics { contentDescription = "Grafiek met verwachte neerslag" },
    ) {
        if (points.isEmpty()) return@Canvas
        val axisLabelHeight = 18.dp.toPx()
        val leftPad = 4.dp.toPx()
        val rightPad = 40.dp.toPx()
        val chartW = size.width - leftPad - rightPad
        val chartH = size.height - axisLabelHeight
        val maxValue = max(6f, points.maxOf { it.mmPerHour } * 1.1f)

        fun yFor(v: Float) = chartH - (v.coerceAtMost(maxValue) / maxValue) * chartH

        // Hulplijnen licht/matig/zwaar
        RAIN_GUIDES.forEach { (value, label) ->
            val y = yFor(value)
            drawLine(
                gridColor, Offset(leftPad, y), Offset(leftPad + chartW, y), strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
            val layout = measurer.measure(label, labelStyle)
            drawText(layout, topLeft = Offset(leftPad + chartW + 6.dp.toPx(), y - layout.size.height / 2f))
        }
        drawLine(gridColor, Offset(leftPad, chartH), Offset(leftPad + chartW, chartH), strokeWidth = 1.dp.toPx())

        // Staven
        val slot = chartW / points.size
        val barW = slot * 0.7f
        points.forEachIndexed { i, p ->
            val x = leftPad + i * slot + (slot - barW) / 2
            val isHighlight = highlight != null && p.time == highlight
            if (p.mmPerHour >= 0.05f) {
                val top = yFor(p.mmPerHour)
                drawRoundRect(
                    color = if (isHighlight) highlightColor else RainBlue,
                    topLeft = Offset(x, top),
                    size = Size(barW, chartH - top),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            if (isHighlight) {
                drawLine(
                    highlightColor.copy(alpha = 0.5f), Offset(x + barW / 2, 0f), Offset(x + barW / 2, chartH),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }

        // Tijdlabels: elk half uur
        points.forEachIndexed { i, p ->
            if (i % 6 != 0) return@forEachIndexed
            val text = if (i == 0) "nu" else formatClock(p.time)
            val layout = measurer.measure(text, labelStyle)
            val cx = leftPad + i * slot + slot / 2
            val x = (cx - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(x, chartH + 3.dp.toPx()))
        }
    }
}

/** Korte samenvatting in woorden, bijvoorbeeld "Droog tot 13:30" of "Regen vanaf 14:25". */
fun rainSummary(points: List<RainPoint>): String {
    if (points.isEmpty()) return "Geen neerslagverwachting beschikbaar"
    val wet = 0.1f
    val first = points.first()
    val totalMm = points.drop(1).sumOf { it.mmPerHour.toDouble() } / 12.0
    return if (first.mmPerHour >= wet) {
        val dryAt = points.firstOrNull { it.mmPerHour < wet }
        if (dryAt == null) {
            "Het blijft de komende 2 uur regenen (%.1f mm)".format(DUTCH, totalMm)
        } else {
            "Het regent nu, droog vanaf ${formatClock(dryAt.time)}"
        }
    } else {
        val rainAt = points.firstOrNull { it.mmPerHour >= wet }
        if (rainAt == null) "Droog tot minstens ${formatClock(points.last().time)}"
        else "Regen verwacht vanaf ${formatClock(rainAt.time)}"
    }
}
