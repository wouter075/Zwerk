package io.github.wouter075.zwerk.ui.widget

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import io.github.wouter075.zwerk.domain.RainPoint
import java.io.File
import java.time.Instant

/** Wat de widget laat zien; wordt als JSON bewaard zodat de widget niet zelf hoeft te downloaden. */
@Serializable
data class WidgetSnapshot(
    /** Neerslagverwachting; blijft staan als een latere ophaalactie mislukt. */
    val points: List<Point> = emptyList(),
    /** Moment waarop [points] zijn opgehaald (epoch-ms), of 0 als er nog geen punten zijn. */
    val fetchedAtMillis: Long = 0,
    /** true als De Bilt is gebruikt omdat er nog geen locatie bekend is. */
    val isFallback: Boolean = false,
    /** Probleem bij de laatste ophaalactie, of null als die gelukt is. */
    val problem: Problem? = null,
    /** Foutmelding bij [Problem.FAILED]. */
    val message: String? = null,
) {
    @Serializable
    data class Point(val timeMillis: Long, val mmPerHour: Float)

    enum class Problem { NO_KEY, OUTSIDE_AREA, FAILED }

    fun rainPoints(): List<RainPoint> = points.map { RainPoint(Instant.ofEpochMilli(it.timeMillis), it.mmPerHour) }

    companion object {
        fun of(rain: List<RainPoint>, fetchedAt: Instant, isFallback: Boolean) = WidgetSnapshot(
            points = rain.map { Point(it.time.toEpochMilli(), it.mmPerHour) },
            fetchedAtMillis = fetchedAt.toEpochMilli(),
            isFallback = isFallback,
        )
    }
}

/** Lengte van één tijdstap in de KNMI-neerslagverwachting. */
private const val STEP_MILLIS = 5 * 60_000L

/**
 * De punten vanaf het tijdvak waarin [now] valt. Zo klopt de grafiek ook als de gegevens
 * een kwartier oud zijn. Leeg als de hele verwachting al voorbij is.
 */
fun visiblePoints(points: List<RainPoint>, now: Instant): List<RainPoint> =
    points.filter { it.time.toEpochMilli() + STEP_MILLIS > now.toEpochMilli() }

/** Bewaart de [WidgetSnapshot] in één bestand. Veilig om vanuit meerdere threads te gebruiken. */
class WidgetRainStore(dir: File) {
    private val file = File(dir, "widget_rain.json")
    private val json = Json { ignoreUnknownKeys = true }

    @Synchronized
    fun read(): WidgetSnapshot? = runCatching {
        if (file.exists()) json.decodeFromString<WidgetSnapshot>(file.readText()) else null
    }.getOrNull()

    @Synchronized
    fun write(snapshot: WidgetSnapshot) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(snapshot))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }
}
