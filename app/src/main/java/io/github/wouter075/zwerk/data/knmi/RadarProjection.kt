package io.github.wouter075.zwerk.data.knmi

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Polair-stereografische projectie die KNMI gebruikt voor de radarproducten:
 * `+proj=stere +lat_0=90 +lon_0=0 +lat_ts=60 +a=6378137 +b=6356752 +units=km`.
 * Formules volgens Snyder (1987), "Map Projections - A Working Manual", p. 161.
 */
object KnmiStereographic {
    private const val A = 6378.137 // km
    private const val B = 6356.752 // km
    private val E = sqrt(1 - (B / A).pow(2))
    private val LAT_TS = Math.toRadians(60.0)
    private val MC = cos(LAT_TS) / sqrt(1 - (E * sin(LAT_TS)).pow(2))
    private val TC = t(LAT_TS)

    private fun t(phi: Double): Double {
        val es = E * sin(phi)
        return tan(PI / 4 - phi / 2) / ((1 - es) / (1 + es)).pow(E / 2)
    }

    /** lat/lon (graden) -> projectiecoördinaten x, y in km. */
    fun forward(lat: Double, lon: Double, out: DoubleArray = DoubleArray(2)): DoubleArray {
        val rho = A * MC * t(Math.toRadians(lat)) / TC
        val lambda = Math.toRadians(lon)
        out[0] = rho * sin(lambda)
        out[1] = -rho * cos(lambda)
        return out
    }
}

/** Beschrijving van het KNMI-radargrid zoals in de HDF5-groep `geographic`. */
data class RadarGrid(
    val width: Int,
    val height: Int,
    val columnOffset: Double,
    val rowOffset: Double,
    val pixelSizeX: Double,
    val pixelSizeY: Double,
    /** Geografische hoeken: lon/lat-paren linksonder, linksboven, rechtsboven, rechtsonder. */
    val corners: DoubleArray,
) {
    val west: Double get() = minOf(corners[0], corners[2])
    val east: Double get() = maxOf(corners[4], corners[6])
    val south: Double get() = minOf(corners[1], corners[7])
    val north: Double get() = maxOf(corners[3], corners[5])

    /**
     * Celindex (rij * breedte + kolom) voor een lat/lon, of -1 buiten het grid.
     * Pixel (0,0) is linksboven; de linkerbovenhoek ligt op x = -columnOffset, y = -rowOffset.
     */
    fun cellIndex(lat: Double, lon: Double, tmp: DoubleArray = DoubleArray(2)): Int {
        KnmiStereographic.forward(lat, lon, tmp)
        val col = floor((tmp[0] + columnOffset) / pixelSizeX).toInt()
        val row = floor((tmp[1] + rowOffset) / pixelSizeY).toInt()
        if (col < 0 || col >= width || row < 0 || row >= height) return -1
        return row * width + col
    }

    override fun equals(other: Any?): Boolean = other is RadarGrid &&
        width == other.width && height == other.height &&
        columnOffset == other.columnOffset && rowOffset == other.rowOffset &&
        pixelSizeX == other.pixelSizeX && pixelSizeY == other.pixelSizeY &&
        corners.contentEquals(other.corners)

    override fun hashCode(): Int = 31 * (31 * width + height) + corners.contentHashCode()
}
