package io.github.wouter075.zwerk.ui.radar

import android.graphics.Bitmap
import io.github.wouter075.zwerk.data.knmi.RadarGrid
import io.github.wouter075.zwerk.data.knmi.RainLevels
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

/**
 * Zet een KNMI-radarbeeld (polair-stereografisch grid) om naar een bitmap in Web Mercator,
 * zodat MapLibre hem als rechthoekige [org.maplibre.android.style.sources.ImageSource] exact
 * op de kaart kan leggen. De pixel-naar-cel-tabel wordt één keer berekend en daarna hergebruikt.
 */
class RadarOverlayRenderer(val grid: RadarGrid, val width: Int = 720) {
    val north = grid.north
    val south = grid.south
    val west = grid.west
    val east = grid.east

    val height: Int
    private val lookup: IntArray
    private val pixels: IntArray

    init {
        val lonSpan = Math.toRadians(east - west)
        height = (width * (mercY(north) - mercY(south)) / lonSpan).roundToInt()
        lookup = IntArray(width * height)
        pixels = IntArray(width * height)

        val tmp = DoubleArray(2)
        val yTop = mercY(north)
        val yBottom = mercY(south)
        for (j in 0 until height) {
            val lat = latFromMercY(yTop + (yBottom - yTop) * (j + 0.5) / height)
            for (i in 0 until width) {
                val lon = west + (east - west) * (i + 0.5) / width
                lookup[j * width + i] = grid.cellIndex(lat, lon, tmp)
            }
        }
    }

    fun createBitmap(): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    /** Teken [levels] (zie [RainLevels]) in [target], dat [width] x [height] groot moet zijn. */
    fun render(levels: ByteArray, target: Bitmap) {
        val colors = RainLevels.COLORS
        for (p in lookup.indices) {
            val cell = lookup[p]
            pixels[p] = if (cell < 0) 0 else colors[levels[cell].toInt().coerceIn(0, colors.lastIndex)]
        }
        target.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    private fun mercY(latDeg: Double): Double = ln(tan(PI / 4 + Math.toRadians(latDeg) / 2))
    private fun latFromMercY(y: Double): Double = Math.toDegrees(2 * atan(exp(y)) - PI / 2)
}
