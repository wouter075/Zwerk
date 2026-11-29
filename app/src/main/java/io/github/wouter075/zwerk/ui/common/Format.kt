package io.github.wouter075.zwerk.ui.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.FilterDrama
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.wouter075.zwerk.domain.WeatherKind
import io.github.wouter075.zwerk.domain.weatherKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

val DUTCH: Locale = Locale.forLanguageTag("nl-NL")
val AMSTERDAM: ZoneId = ZoneId.of("Europe/Amsterdam")

private val HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm", DUTCH)
private val DAY_SHORT = DateTimeFormatter.ofPattern("EEE d MMM", DUTCH)
private val DAY_LONG = DateTimeFormatter.ofPattern("EEEE d MMMM", DUTCH)

fun formatClock(instant: Instant): String = HOUR_MINUTE.format(instant.atZone(AMSTERDAM))

fun formatDayShort(date: LocalDate, today: LocalDate = LocalDate.now(AMSTERDAM)): String = when (date) {
    today -> "Vandaag"
    today.plusDays(1) -> "Morgen"
    else -> DAY_SHORT.format(date).replaceFirstChar { it.titlecase(DUTCH) }
}

fun formatDayLong(date: LocalDate, today: LocalDate = LocalDate.now(AMSTERDAM)): String {
    val long = DAY_LONG.format(date).replaceFirstChar { it.titlecase(DUTCH) }
    return when (date) {
        today -> "Vandaag · $long"
        today.plusDays(1) -> "Morgen · $long"
        else -> long
    }
}

fun formatTemp(value: Double?): String = value?.let { "${it.roundToInt()}°" } ?: "–"

fun formatMm(value: Double?): String = when {
    value == null -> "–"
    value < 0.05 -> "0 mm"
    value < 10 -> String.format(DUTCH, "%.1f mm", value)
    else -> "${value.roundToInt()} mm"
}

fun weatherIcon(code: Int?): ImageVector = when (weatherKind(code)) {
    WeatherKind.CLEAR -> Icons.Filled.WbSunny
    WeatherKind.PARTLY_CLOUDY -> Icons.Filled.FilterDrama
    WeatherKind.CLOUDY -> Icons.Filled.Cloud
    WeatherKind.FOG -> Icons.Filled.BlurOn
    WeatherKind.DRIZZLE -> Icons.Filled.Grain
    WeatherKind.RAIN -> Icons.Filled.Umbrella
    WeatherKind.SNOW -> Icons.Filled.AcUnit
    WeatherKind.THUNDER -> Icons.Filled.Thunderstorm
    WeatherKind.UNKNOWN -> Icons.Filled.QuestionMark
}
