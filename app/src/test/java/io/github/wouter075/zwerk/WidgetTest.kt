package io.github.wouter075.zwerk

import io.github.wouter075.zwerk.domain.RainPoint
import io.github.wouter075.zwerk.domain.WidgetStyle
import io.github.wouter075.zwerk.domain.WidgetTextColor
import io.github.wouter075.zwerk.ui.radar.rainSummary
import io.github.wouter075.zwerk.ui.widget.WidgetRainStore
import io.github.wouter075.zwerk.ui.widget.WidgetSnapshot
import io.github.wouter075.zwerk.ui.widget.visiblePoints
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Duration
import java.time.Instant

class WidgetTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val start = Instant.parse("2026-12-01T12:00:00Z")

    /** 25 punten van 5 minuten (0–120 min); regen vanaf minuut 30. */
    private val points = (0..24).map { i ->
        RainPoint(start.plus(Duration.ofMinutes(5L * i)), if (i >= 6) 1.5f else 0f)
    }

    @Test
    fun `punten uit het verleden vallen weg, het huidige tijdvak blijft`() {
        val now = start.plus(Duration.ofMinutes(17)) // valt in het tijdvak van 12:15
        val visible = visiblePoints(points, now)
        assertEquals(start.plus(Duration.ofMinutes(15)), visible.first().time)
        assertEquals(22, visible.size)
    }

    @Test
    fun `verlopen verwachting geeft geen punten`() {
        assertTrue(visiblePoints(points, start.plus(Duration.ofHours(3))).isEmpty())
    }

    @Test
    fun `samenvatting gaat uit van de afgeknipte punten`() {
        val visible = visiblePoints(points, start.plus(Duration.ofMinutes(40)))
        // Het tijdvak van 12:40 heeft al regen.
        assertTrue(rainSummary(visible).startsWith("Het blijft"))
    }

    @Test
    fun `tekstkleur telt pas vanaf 50 procent doorzichtigheid`() {
        assertEquals(false, WidgetStyle(40, WidgetTextColor.LIGHT).lightText(darkTheme = false))
        assertEquals(true, WidgetStyle(50, WidgetTextColor.LIGHT).lightText(darkTheme = false))
        assertEquals(false, WidgetStyle(50, WidgetTextColor.DARK).lightText(darkTheme = true))
        assertEquals(true, WidgetStyle(100, WidgetTextColor.THEME).lightText(darkTheme = true))
    }

    @Test
    fun `snapshot overleeft opslaan en teruglezen`() {
        val store = WidgetRainStore(tmp.root)
        assertNull(store.read())

        val snapshot = WidgetSnapshot.of(points, start, isFallback = true)
            .copy(problem = WidgetSnapshot.Problem.FAILED, message = "Geen verbinding met het KNMI.")
        store.write(snapshot)

        val read = store.read()
        assertEquals(snapshot, read)
        assertEquals(points, read!!.rainPoints())
    }
}
