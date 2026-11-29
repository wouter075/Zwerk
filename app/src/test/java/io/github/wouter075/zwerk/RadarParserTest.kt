package io.github.wouter075.zwerk

import io.github.wouter075.zwerk.data.knmi.RadarHdf5Parser
import io.github.wouter075.zwerk.data.knmi.RainLevels
import io.github.wouter075.zwerk.domain.UserLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Duration
import java.time.Instant

class RadarParserTest {

    private fun resource(name: String) = File(javaClass.classLoader!!.getResource(name)!!.toURI())

    @Test
    fun `actuele radar heeft één beeld met juiste tijd en grid`() {
        val parsed = RadarHdf5Parser.parse(resource("RAD_NL25_RAC_RT_202611291025.h5"))
        assertEquals(700, parsed.grid.width)
        assertEquals(765, parsed.grid.height)
        assertEquals(1, parsed.frames.size)
        assertEquals(Instant.parse("2026-11-29T10:25:00Z"), parsed.frames[0].time)
        // Referentie (h5py): 119677 cellen met >= 0,1 mm/u.
        val wet = parsed.frames[0].levels.count { it > 0 }
        assertEquals(119677, wet)
    }

    @Test
    fun `nowcast heeft 25 beelden met stappen van 5 minuten en regen op de locatie`() {
        val parsed = RadarHdf5Parser.parse(resource("RAD_NL25_RAC_FM_202611291025.h5"), UserLocation.DE_BILT)
        assertEquals(25, parsed.frames.size)
        assertEquals(Instant.parse("2026-11-29T10:25:00Z"), parsed.frames.first().time)
        assertEquals(Instant.parse("2026-11-29T12:25:00Z"), parsed.frames.last().time)
        parsed.frames.zipWithNext().forEach { (a, b) ->
            assertEquals(Duration.ofMinutes(5), Duration.between(a.time, b.time))
        }
        // Referentiewaarden (h5py, 3x3 rond De Bilt, PV * 0,01 * 12).
        assertEquals(0.0267f, parsed.frames[0].rainAtPoint!!, 0.001f)
        assertEquals(0.0f, parsed.frames[1].rainAtPoint!!, 0.001f)
        assertEquals(0.40f, parsed.frames[24].rainAtPoint!!, 0.001f)
    }

    @Test
    fun `zonder locatie geen puntwaarde`() {
        val parsed = RadarHdf5Parser.parse(resource("RAD_NL25_RAC_RT_202611291025.h5"))
        assertNull(parsed.frames[0].rainAtPoint)
    }

    @Test
    fun `kalibratieformules worden gelezen`() {
        assertEquals(0.01 to 0.0, RadarHdf5Parser.parseCalibration("GEO=0.010000*PV+0.000000"))
        assertEquals(0.16 to -20.24, RadarHdf5Parser.parseCalibration("GEO=0.16*PV+-20.24"))
    }

    @Test
    fun `intensiteitsklassen`() {
        assertEquals(0, RainLevels.levelOf(0.05f))
        assertEquals(1, RainLevels.levelOf(0.1f))
        assertEquals(6, RainLevels.levelOf(7f))
        assertEquals(9, RainLevels.levelOf(80f))
        assertNotNull(RainLevels.COLORS.getOrNull(9))
        assertTrue(RainLevels.COLORS.size == RainLevels.THRESHOLDS.size + 1)
    }
}
