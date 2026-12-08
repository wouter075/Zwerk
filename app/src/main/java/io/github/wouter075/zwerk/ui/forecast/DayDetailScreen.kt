package io.github.wouter075.zwerk.ui.forecast

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.wouter075.zwerk.domain.DayForecast
import io.github.wouter075.zwerk.domain.HourForecast
import io.github.wouter075.zwerk.domain.beaufort
import io.github.wouter075.zwerk.domain.compassDirection
import io.github.wouter075.zwerk.domain.weatherDescription
import io.github.wouter075.zwerk.ui.common.AMSTERDAM
import io.github.wouter075.zwerk.ui.common.formatDayLong
import io.github.wouter075.zwerk.ui.common.formatMm
import io.github.wouter075.zwerk.ui.common.formatTemp
import io.github.wouter075.zwerk.ui.common.weatherIcon
import io.github.wouter075.zwerk.ui.theme.RainBlue
import io.github.wouter075.zwerk.ui.theme.TempOrange
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailScreen(day: DayForecast?, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(day?.let { formatDayLong(it.date) } ?: "Verwachting") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Terug")
                }
            },
        )
        if (day == null) {
            Text("Deze dag is niet (meer) beschikbaar.", Modifier.padding(16.dp))
            return
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
            item { Summary(day) }
            if (day.hours.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Verloop", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LegendDot(TempOrange, "temperatuur (°C)")
                                Spacer(Modifier.width(12.dp))
                                LegendDot(RainBlue, "neerslag (mm)")
                            }
                            Spacer(Modifier.height(8.dp))
                            HourlyChart(day.hours, Modifier.fillMaxWidth().height(180.dp))
                        }
                    }
                }
                item {
                    Text(
                        "Per uur",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp),
                    )
                }
                items(day.hours, key = { it.time.toString() }) { hour ->
                    HourRow(hour)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun Summary(day: DayForecast) {
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(weatherIcon(day.weatherCode), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(weatherDescription(day.weatherCode), style = MaterialTheme.typography.titleLarge)
            Text(
                "Neerslag ${formatMm(day.precipitationSumMm)}" +
                    (day.precipitationProbabilityMax?.let { " · kans $it%" } ?: "") +
                    (day.windSpeedMaxKmh?.let { " · wind max ${beaufort(it)} Bft" } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatTemp(day.tempMax), style = MaterialTheme.typography.headlineMedium)
            Text(formatTemp(day.tempMin), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(8.dp)) { drawCircle(color) }
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HourRow(hour: HourForecast) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "%02d:00".format(hour.time.hour),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(52.dp),
        )
        Icon(weatherIcon(hour.weatherCode), weatherDescription(hour.weatherCode), Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Text(formatTemp(hour.temperature), Modifier.width(44.dp), style = MaterialTheme.typography.bodyLarge)
        Column(Modifier.weight(1f)) {
            Text(formatMm(hour.precipitationMm), style = MaterialTheme.typography.bodyMedium, color = RainBlue)
            hour.precipitationProbability?.let {
                Text("$it% kans", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (hour.windSpeedKmh != null) {
            hour.windDirectionDeg?.let { deg ->
                // De pijl wijst waar de wind naartoe waait.
                Icon(
                    Icons.Filled.Navigation,
                    contentDescription = "Wind uit ${compassDirection(deg)}",
                    modifier = Modifier.size(16.dp).rotate(deg + 180f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                "${hour.windDirectionDeg?.let { compassDirection(it) + " " } ?: ""}${beaufort(hour.windSpeedKmh)} Bft",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.width(64.dp),
            )
        }
    }
}

/**
 * Waar [now] valt in [hours], als (fractionele) index: uur i staat midden in slot i.
 * Null als [now] buiten de grafiek valt, bijvoorbeeld op een andere dag.
 */
internal fun nowFraction(hours: List<HourForecast>, now: LocalDateTime): Float? {
    if (hours.isEmpty()) return null
    val minutes = Duration.between(hours.first().time, now).toMinutes()
    val fraction = minutes / 60f
    // Tot een half uur na het laatste uur valt de lijn nog binnen de grafiek.
    return fraction.takeIf { it >= 0f && it <= hours.size - 0.5f }
}

/** Temperatuur als lijn, neerslag als staven, per uur. */
@Composable
private fun HourlyChart(hours: List<HourForecast>, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val nowColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val labelStyle = TextStyle(fontSize = 10.sp, color = labelColor)
    val nowLabelStyle = TextStyle(fontSize = 10.sp, color = nowColor, fontWeight = FontWeight.Medium)

    // De huidige tijd, elke minuut bijgewerkt zodat de nu-lijn meeschuift.
    val now by produceState(LocalDateTime.now(AMSTERDAM)) {
        while (true) {
            delay(60_000L - System.currentTimeMillis() % 60_000L)
            value = LocalDateTime.now(AMSTERDAM)
        }
    }
    val nowAt = nowFraction(hours, now)
    val description = "Grafiek van temperatuur en neerslag per uur" +
        (nowAt?.let { ", nu %02d:%02d".format(now.hour, now.minute) } ?: "")

    Canvas(modifier.semantics { contentDescription = description }) {
        val bottomPad = 16.dp.toPx()
        val topPad = 14.dp.toPx()
        val chartH = size.height - bottomPad - topPad
        val slot = size.width / hours.size

        // Nu-markering: dunne stippellijn met een klein label, achter de rest.
        if (nowAt != null) {
            val x = slot / 2 + nowAt * slot
            drawLine(
                nowColor,
                Offset(x, topPad),
                Offset(x, topPad + chartH),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
            )
            val layout = measurer.measure("nu", nowLabelStyle)
            val lx = (x - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(lx, topPad - layout.size.height))
        }

        // Neerslagstaven, schaal minimaal 2 mm per uur.
        val maxRain = max(2.0, hours.maxOf { it.precipitationMm ?: 0.0 })
        hours.forEachIndexed { i, h ->
            val mm = h.precipitationMm ?: 0.0
            if (mm >= 0.05) {
                val barH = (mm / maxRain * chartH * 0.6).toFloat()
                drawRoundRect(
                    RainBlue.copy(alpha = 0.75f),
                    topLeft = Offset(i * slot + slot * 0.15f, topPad + chartH - barH),
                    size = Size(slot * 0.7f, barH),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
        }
        drawLine(gridColor, Offset(0f, topPad + chartH), Offset(size.width, topPad + chartH), 1.dp.toPx())

        // Temperatuurlijn
        val temps = hours.mapNotNull { it.temperature }
        if (temps.isNotEmpty()) {
            val lo = floor(temps.min()) - 1
            val hi = ceil(temps.max()) + 1
            fun y(t: Double) = (topPad + chartH - (t - lo) / (hi - lo) * chartH).toFloat()
            val path = Path()
            var started = false
            hours.forEachIndexed { i, h ->
                val t = h.temperature ?: return@forEachIndexed
                val x = i * slot + slot / 2
                if (!started) { path.moveTo(x, y(t)); started = true } else path.lineTo(x, y(t))
            }
            drawPath(path, TempOrange, style = Stroke(width = 2.5.dp.toPx()))
            hours.forEachIndexed { i, h ->
                val t = h.temperature ?: return@forEachIndexed
                if (i % 3 != 0) return@forEachIndexed
                val x = i * slot + slot / 2
                drawCircle(TempOrange, 3.dp.toPx(), Offset(x, y(t)))
                val layout = measurer.measure("${t.roundToInt()}°", labelStyle)
                drawText(layout, topLeft = Offset(x - layout.size.width / 2f, y(t) - layout.size.height - 2.dp.toPx()))
            }
        }

        // Uurlabels
        hours.forEachIndexed { i, h ->
            if (i % 3 != 0) return@forEachIndexed
            val layout = measurer.measure("%02d".format(h.time.hour), labelStyle)
            val x = (i * slot + slot / 2 - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(x, topPad + chartH + 2.dp.toPx()))
        }
    }
}
