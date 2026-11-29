package io.github.wouter075.zwerk.data.openmeteo

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import io.github.wouter075.zwerk.domain.DayForecast
import io.github.wouter075.zwerk.domain.GeoPoint
import io.github.wouter075.zwerk.domain.HourForecast
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

class ForecastException(message: String, cause: Throwable? = null) : Exception(message, cause)

@Serializable
internal data class OpenMeteoResponse(
    val daily: Daily,
    val hourly: Hourly,
) {
    @Serializable
    data class Daily(
        val time: List<String>,
        @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
        @SerialName("temperature_2m_max") val tempMax: List<Double?> = emptyList(),
        @SerialName("temperature_2m_min") val tempMin: List<Double?> = emptyList(),
        @SerialName("precipitation_sum") val precipitationSum: List<Double?> = emptyList(),
        @SerialName("precipitation_probability_max") val precipitationProbabilityMax: List<Int?> = emptyList(),
        @SerialName("wind_speed_10m_max") val windSpeedMax: List<Double?> = emptyList(),
    )

    @Serializable
    data class Hourly(
        val time: List<String>,
        @SerialName("temperature_2m") val temperature: List<Double?> = emptyList(),
        val precipitation: List<Double?> = emptyList(),
        @SerialName("precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
        @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
        @SerialName("wind_speed_10m") val windSpeed: List<Double?> = emptyList(),
        @SerialName("wind_direction_10m") val windDirection: List<Int?> = emptyList(),
    )
}

/**
 * Dag- en uurverwachting via Open-Meteo met het KNMI HARMONIE-model (`knmi_seamless`).
 * Gratis, zonder API-key. Data: CC-BY 4.0, https://open-meteo.com
 */
class ForecastRepository(
    private val client: OkHttpClient,
    private val json: Json,
    private val baseUrl: String = "https://api.open-meteo.com/v1/forecast",
) {
    suspend fun load(point: GeoPoint): List<DayForecast> = withContext(Dispatchers.IO) {
        val url = baseUrl.toHttpUrl().newBuilder()
            .addQueryParameter("latitude", "%.2f".format(Locale.ROOT, point.lat))
            .addQueryParameter("longitude", "%.2f".format(Locale.ROOT, point.lon))
            .addQueryParameter("models", "knmi_seamless")
            .addQueryParameter("timezone", "Europe/Amsterdam")
            .addQueryParameter("forecast_days", "10")
            .addQueryParameter(
                "daily",
                "weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum," +
                    "precipitation_probability_max,wind_speed_10m_max",
            )
            .addQueryParameter(
                "hourly",
                "temperature_2m,precipitation,precipitation_probability,weather_code," +
                    "wind_speed_10m,wind_direction_10m",
            )
            .build()
        val body = try {
            client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw ForecastException("De weersverwachting is niet beschikbaar (HTTP ${resp.code}).")
                resp.body.string()
            }
        } catch (e: IOException) {
            throw ForecastException("Geen verbinding met Open-Meteo.", e)
        }
        parse(body)
    }

    internal fun parse(body: String): List<DayForecast> {
        val r = json.decodeFromString<OpenMeteoResponse>(body)
        val h = r.hourly
        val hours = h.time.indices.map { i ->
            HourForecast(
                time = LocalDateTime.parse(h.time[i]),
                temperature = h.temperature.getOrNull(i),
                precipitationMm = h.precipitation.getOrNull(i),
                precipitationProbability = h.precipitationProbability.getOrNull(i),
                weatherCode = h.weatherCode.getOrNull(i),
                windSpeedKmh = h.windSpeed.getOrNull(i),
                windDirectionDeg = h.windDirection.getOrNull(i),
            )
        }.groupBy { it.time.toLocalDate() }

        val d = r.daily
        return d.time.indices.map { i ->
            val date = LocalDate.parse(d.time[i])
            DayForecast(
                date = date,
                weatherCode = d.weatherCode.getOrNull(i),
                tempMax = d.tempMax.getOrNull(i),
                tempMin = d.tempMin.getOrNull(i),
                precipitationSumMm = d.precipitationSum.getOrNull(i),
                precipitationProbabilityMax = d.precipitationProbabilityMax.getOrNull(i),
                windSpeedMaxKmh = d.windSpeedMax.getOrNull(i),
                hours = hours[date].orEmpty(),
            )
        }
    }
}
