package io.github.wouter075.zwerk.data.knmi

import io.jhdf.HdfFile
import io.jhdf.api.Node
import io.github.wouter075.zwerk.domain.GeoPoint
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/** Eén radarbeeld: intensiteitsklasse per gridcel plus de waarde op de gebruikerslocatie. */
class ParsedFrame(
    val time: Instant,
    /** Klasse per cel volgens [RainLevels], rij voor rij vanaf linksboven. */
    val levels: ByteArray,
    /** Intensiteit in mm/u op het gevraagde punt (gemiddelde van 3x3 cellen), of null. */
    val rainAtPoint: Float?,
)

class ParsedRadarFile(val grid: RadarGrid, val frames: List<ParsedFrame>)

/**
 * Leest KNMI-radarbestanden (KNMI HDF5 v3.6) van de datasets
 * `nl_rdr_data_rtcor_5m` (1 beeld) en `radar_forecast` (25 beelden, +0 t/m +120 min).
 *
 * Elk `imageN/image_data` is uint16 met kalibratie `GEO = gain * PV + offset` in mm per 5 minuten;
 * `calibration_missing_data` en `calibration_out_of_image` markeren cellen zonder data.
 */
object RadarHdf5Parser {

    private val KNMI_TIME: DateTimeFormatter = DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .appendPattern("dd-MMM-yyyy;HH:mm:ss.SSS")
        .toFormatter(Locale.ENGLISH)

    private val CALIBRATION = Regex("""GEO=([-+0-9.eE]+)\*PV\+?([-+0-9.eE]+)""")

    fun parse(file: File, samplePoint: GeoPoint? = null): ParsedRadarFile = HdfFile(file).use { hdf ->
        val grid = readGrid(hdf.getByPath("geographic"))
        val sampleCells = samplePoint?.let { sampleCells(grid, it) }

        val overview = hdf.getByPath("overview")
        val imageCount = overview.attr("number_image_groups").firstInt()
        val fallbackTime = overview.attr("product_datetime_end").asText()

        val frames = (1..imageCount).mapNotNull { i ->
            val group = hdf.getByPath("image$i")
            val parameter = group.attrOrNull("image_geo_parameter")?.asText() ?: ""
            if (!parameter.startsWith("PRECIP")) return@mapNotNull null

            val calibration = hdf.getByPath("image$i/calibration")
            val (gain, offset) = parseCalibration(calibration.attr("calibration_formulas").asText())
            val missing = calibration.attrOrNull("calibration_missing_data")?.firstInt() ?: 65534
            val outside = calibration.attrOrNull("calibration_out_of_image")?.firstInt() ?: 65535

            val raw = toIntArray(hdf.getDatasetByPath("image$i/image_data").dataFlat)
            require(raw.size == grid.width * grid.height) { "Onverwachte grootte van image$i: ${raw.size}" }

            // mm per 5 minuten -> mm per uur
            val factor = (gain * 12.0).toFloat()
            val off = (offset * 12.0).toFloat()
            val levels = ByteArray(raw.size)
            for (c in raw.indices) {
                val pv = raw[c]
                if (pv == missing || pv == outside) continue
                levels[c] = RainLevels.levelOf(pv * factor + off).toByte()
            }

            val rain = sampleCells?.let { cells ->
                var sum = 0f
                var n = 0
                for (c in cells) {
                    val pv = raw[c]
                    if (pv == missing || pv == outside) continue
                    sum += pv * factor + off
                    n++
                }
                if (n == 0) null else (sum / n).coerceAtLeast(0f)
            }

            val timeText = group.attrOrNull("image_datetime_valid")?.asText() ?: fallbackTime
            ParsedFrame(parseTime(timeText), levels, rain)
        }
        ParsedRadarFile(grid, frames.sortedBy { it.time })
    }

    /** Bijv. "29-NOV-2026;10:25:00.000" (UTC). */
    internal fun parseTime(text: String): Instant =
        LocalDateTime.parse(text.trim(), KNMI_TIME).toInstant(ZoneOffset.UTC)

    internal fun parseCalibration(formula: String): Pair<Double, Double> {
        val m = CALIBRATION.find(formula.replace(" ", ""))
            ?: throw IllegalArgumentException("Onbekende kalibratie: $formula")
        return m.groupValues[1].toDouble() to m.groupValues[2].toDouble()
    }

    private fun readGrid(geo: Node): RadarGrid = RadarGrid(
        width = geo.attr("geo_number_columns").firstInt(),
        height = geo.attr("geo_number_rows").firstInt(),
        columnOffset = geo.attr("geo_column_offset").firstDouble(),
        rowOffset = geo.attr("geo_row_offset").firstDouble(),
        pixelSizeX = geo.attr("geo_pixel_size_x").firstDouble(),
        pixelSizeY = geo.attr("geo_pixel_size_y").firstDouble(),
        corners = geo.attr("geo_product_corners").doubles(),
    )

    /** 3x3 cellen rond het punt (binnen het grid), of null als het punt buiten het grid valt. */
    private fun sampleCells(grid: RadarGrid, p: GeoPoint): IntArray? {
        val center = grid.cellIndex(p.lat, p.lon)
        if (center < 0) return null
        val row = center / grid.width
        val col = center % grid.width
        val cells = ArrayList<Int>(9)
        for (dr in -1..1) for (dc in -1..1) {
            val r = row + dr
            val c = col + dc
            if (r in 0 until grid.height && c in 0 until grid.width) cells += r * grid.width + c
        }
        return cells.toIntArray()
    }

    // --- Hulpfuncties voor jHDF-attributen (die als String, array of scalar terugkomen) ---

    private fun Node.attr(name: String): Any =
        getAttribute(name)?.data ?: throw IllegalArgumentException("Attribuut $name ontbreekt in $path")

    private fun Node.attrOrNull(name: String): Any? = getAttribute(name)?.data

    private fun Any.asText(): String = when (this) {
        is String -> this
        is Array<*> -> (firstOrNull() as? String) ?: error("Geen tekst: $this")
        is ByteArray -> String(this, Charsets.US_ASCII)
        else -> toString()
    }.trimEnd('\u0000').trim()

    private fun Any.doubles(): DoubleArray = when (this) {
        is FloatArray -> DoubleArray(size) { this[it].toDouble() }
        is DoubleArray -> this
        is IntArray -> DoubleArray(size) { this[it].toDouble() }
        is LongArray -> DoubleArray(size) { this[it].toDouble() }
        is ShortArray -> DoubleArray(size) { this[it].toDouble() }
        is Number -> doubleArrayOf(toDouble())
        is Array<*> -> DoubleArray(size) { (this[it] as Number).toDouble() }
        else -> error("Geen getal: $this")
    }

    private fun Any.firstDouble(): Double = doubles().first()
    private fun Any.firstInt(): Int = firstDouble().toInt()

    /** jHDF levert uint16 als int[] (of short/char); normaliseer naar niet-negatieve ints. */
    private fun toIntArray(data: Any): IntArray = when (data) {
        is IntArray -> data
        is ShortArray -> IntArray(data.size) { data[it].toInt() and 0xFFFF }
        is CharArray -> IntArray(data.size) { data[it].code }
        is LongArray -> IntArray(data.size) { data[it].toInt() }
        is ByteArray -> IntArray(data.size) { data[it].toInt() and 0xFF }
        else -> error("Onbekend datatype: ${data.javaClass}")
    }
}
