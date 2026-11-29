package io.github.wouter075.zwerk.domain

import kotlin.math.roundToInt

/** Omschrijving van een WMO-weercode (zoals Open-Meteo die levert). */
fun weatherDescription(code: Int?): String = when (code) {
    0 -> "Onbewolkt"
    1 -> "Overwegend helder"
    2 -> "Half bewolkt"
    3 -> "Bewolkt"
    45, 48 -> "Mist"
    51, 53, 55 -> "Motregen"
    56, 57 -> "IJzel"
    61 -> "Lichte regen"
    63 -> "Regen"
    65 -> "Zware regen"
    66, 67 -> "IJzel"
    71 -> "Lichte sneeuw"
    73 -> "Sneeuw"
    75 -> "Zware sneeuw"
    77 -> "Korrelsneeuw"
    80 -> "Lichte buien"
    81 -> "Buien"
    82 -> "Zware buien"
    85, 86 -> "Sneeuwbuien"
    95 -> "Onweer"
    96, 99 -> "Onweer met hagel"
    null -> "Onbekend"
    else -> "Onbekend"
}

enum class WeatherKind { CLEAR, PARTLY_CLOUDY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, THUNDER, UNKNOWN }

fun weatherKind(code: Int?): WeatherKind = when (code) {
    0, 1 -> WeatherKind.CLEAR
    2 -> WeatherKind.PARTLY_CLOUDY
    3 -> WeatherKind.CLOUDY
    45, 48 -> WeatherKind.FOG
    51, 53, 55, 56, 57 -> WeatherKind.DRIZZLE
    61, 63, 65, 66, 67, 80, 81, 82 -> WeatherKind.RAIN
    71, 73, 75, 77, 85, 86 -> WeatherKind.SNOW
    95, 96, 99 -> WeatherKind.THUNDER
    else -> WeatherKind.UNKNOWN
}

/** Windkracht in Beaufort op basis van km/u. */
fun beaufort(kmh: Double): Int {
    val limits = doubleArrayOf(1.0, 6.0, 12.0, 20.0, 29.0, 39.0, 50.0, 62.0, 75.0, 89.0, 103.0, 118.0)
    val idx = limits.indexOfFirst { kmh < it }
    return if (idx == -1) 12 else idx
}

/** Windrichting (waar de wind vandaan komt) als Nederlandse kompasrichting. */
fun compassDirection(deg: Int): String {
    val names = arrayOf("N", "NO", "O", "ZO", "Z", "ZW", "W", "NW")
    val i = (((deg % 360 + 360) % 360) / 45.0).roundToInt() % 8
    return names[i]
}
