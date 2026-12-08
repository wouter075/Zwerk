package io.github.wouter075.zwerk

import kotlinx.serialization.json.Json
import io.github.wouter075.zwerk.data.openmeteo.ForecastRepository
import io.github.wouter075.zwerk.domain.HourForecast
import io.github.wouter075.zwerk.domain.RainPoint
import io.github.wouter075.zwerk.domain.beaufort
import io.github.wouter075.zwerk.domain.compassDirection
import io.github.wouter075.zwerk.ui.forecast.nowFraction
import io.github.wouter075.zwerk.ui.radar.rainSummary
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ForecastAndTextTest {

    @Test
    fun `Open-Meteo antwoord wordt in dagen met uren verdeeld`() {
        val body = javaClass.classLoader!!.getResource("openmeteo_debilt.json")!!.readText()
        val days = ForecastRepository(OkHttpClient(), Json { ignoreUnknownKeys = true }).parse(body)
        assertEquals(2, days.size)
        assertEquals(LocalDate.parse("2026-11-29"), days[0].date)
        days.forEach { day ->
            assertEquals(24, day.hours.size)
            assertTrue(day.hours.all { it.time.toLocalDate() == day.date })
        }
    }

    @Test
    fun `windkracht en richting`() {
        assertEquals(0, beaufort(0.5))
        assertEquals(3, beaufort(15.0))
        assertEquals(12, beaufort(130.0))
        assertEquals("N", compassDirection(0))
        assertEquals("ZW", compassDirection(225))
        assertEquals("N", compassDirection(350))
    }

    private fun points(vararg mmh: Float): List<RainPoint> {
        val start = Instant.parse("2026-11-29T12:00:00Z") // 13:00 in Amsterdam
        return mmh.mapIndexed { i, v -> RainPoint(start.plusSeconds(i * 300L), v) }
    }

    @Test
    fun `samenvatting van de neerslag`() {
        assertEquals("Droog tot minstens 13:10", rainSummary(points(0f, 0f, 0f)))
        assertEquals("Regen verwacht vanaf 13:05", rainSummary(points(0f, 0.5f, 1f)))
        assertEquals("Het regent nu, droog vanaf 13:10", rainSummary(points(2f, 1f, 0f)))
        assertTrue(rainSummary(points(2f, 2f, 2f)).startsWith("Het blijft de komende 2 uur regenen"))
    }

    @Test
    fun `nu-markering valt op de juiste plek in de uurgrafiek`() {
        val day = LocalDate.parse("2026-12-08")
        val hours = (0 until 24).map {
            HourForecast(day.atTime(it, 0), 5.0, 0.0, null, null, null, null)
        }
        assertEquals(14.5f, nowFraction(hours, day.atTime(14, 30))!!, 0.001f)
        assertEquals(0f, nowFraction(hours, day.atTime(0, 0))!!, 0.001f)
        assertEquals(23.5f, nowFraction(hours, day.atTime(23, 30))!!, 0.001f)
        assertNull(nowFraction(hours, day.atTime(23, 45)))
        assertNull(nowFraction(hours, day.minusDays(1).atTime(12, 0)))
        assertNull(nowFraction(hours, day.plusDays(1).atTime(12, 0)))
        assertNull(nowFraction(emptyList(), day.atTime(12, 0)))
    }
}
