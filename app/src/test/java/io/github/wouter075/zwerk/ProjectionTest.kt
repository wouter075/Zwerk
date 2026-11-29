package io.github.wouter075.zwerk

import io.github.wouter075.zwerk.data.knmi.KnmiStereographic
import io.github.wouter075.zwerk.data.knmi.RadarGrid
import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectionTest {

    private val grid = RadarGrid(
        width = 700, height = 765,
        columnOffset = 0.0, rowOffset = 3650.0,
        pixelSizeX = 1.0, pixelSizeY = -1.0,
        corners = doubleArrayOf(0.0, 49.362064, 0.0, 55.973602, 10.856453, 55.388973, 9.0093, 48.8953),
    )

    @Test
    fun `hoeken van het KNMI-grid vallen op de randen`() {
        val ll = KnmiStereographic.forward(49.362064, 0.0)
        assertEquals(0.0, ll[0], 0.01)
        assertEquals(-4415.0, ll[1], 0.01)

        val ur = KnmiStereographic.forward(55.388973, 10.856453)
        assertEquals(700.0, ur[0], 0.01)
        assertEquals(-3650.0, ur[1], 0.01)
    }

    @Test
    fun `De Bilt valt in de verwachte cel`() {
        val index = grid.cellIndex(52.101, 5.178)
        assertEquals(427, index / grid.width)
        assertEquals(369, index % grid.width)
    }

    @Test
    fun `buiten het grid geeft -1`() {
        assertEquals(-1, grid.cellIndex(45.0, 5.0))
        assertEquals(-1, grid.cellIndex(52.0, -3.0))
    }
}
