package io.github.wouter075.zwerk.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

data class GeoPoint(val lat: Double, val lon: Double)

/** De locatie waarvoor de app gegevens toont. */
data class UserLocation(
    val point: GeoPoint,
    /** true als er geen locatietoestemming/fix is en De Bilt wordt gebruikt. */
    val isFallback: Boolean,
) {
    companion object {
        val DE_BILT = GeoPoint(52.101, 5.178)
        val FALLBACK = UserLocation(DE_BILT, isFallback = true)
    }
}

/** Neerslagintensiteit op één moment. */
data class RainPoint(val time: Instant, val mmPerHour: Float)

data class HourForecast(
    val time: LocalDateTime,
    val temperature: Double?,
    val precipitationMm: Double?,
    val precipitationProbability: Int?,
    val weatherCode: Int?,
    val windSpeedKmh: Double?,
    val windDirectionDeg: Int?,
)

data class DayForecast(
    val date: LocalDate,
    val weatherCode: Int?,
    val tempMax: Double?,
    val tempMin: Double?,
    val precipitationSumMm: Double?,
    val precipitationProbabilityMax: Int?,
    val windSpeedMaxKmh: Double?,
    val hours: List<HourForecast>,
)
