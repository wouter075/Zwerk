package io.github.wouter075.zwerk.data.knmi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import io.github.wouter075.zwerk.domain.GeoPoint
import io.github.wouter075.zwerk.domain.RainPoint
import java.io.File
import java.time.Instant

class RadarFrame(
    val time: Instant,
    val isForecast: Boolean,
    val levels: ByteArray,
)

data class RadarData(
    val grid: RadarGrid,
    /** Alle beelden op tijdvolgorde: verleden (radar), nu, en verwachting. */
    val frames: List<RadarFrame>,
    /** Index van het meest recente gemeten beeld ("nu"). */
    val nowIndex: Int,
    /** Verwachte neerslag op de locatie voor de komende 2 uur, of null als de locatie buiten het radarbeeld valt. */
    val rain: List<RainPoint>?,
    /** Gezet als er geen verbinding was en oudere, opgeslagen gegevens worden getoond. */
    val staleReason: KnmiException? = null,
)

/**
 * Haalt radarbeelden en de neerslagverwachting op bij het KNMI en bewaart ze in [cacheDir].
 * Bestanden worden alleen gedownload als ze nog niet in de cache staan.
 */
class RadarRepository(
    private val api: KnmiApi,
    cacheRoot: File,
    private val historyFrames: Int = 12, // 1 uur terug
) {
    private val cacheDir = File(cacheRoot, "knmi").apply { mkdirs() }
    private val mutex = Mutex()

    /** Geparste radarbeelden (zonder locatie), per bestandsnaam. */
    private val radarCache = HashMap<String, ParsedFrame>()

    /** Laatste geslaagde ophaalactie, om de API niet onnodig te belasten. */
    private var lastFetch: Pair<List<File>, File?>? = null
    private var lastFetchKey: String? = null
    private var lastFetchAt = 0L

    /**
     * @param force negeer de korte cache van de bestandslijst (bij handmatig verversen).
     */
    suspend fun load(apiKey: String?, location: GeoPoint?, force: Boolean = false): RadarData = mutex.withLock {
        if (apiKey.isNullOrBlank()) throw KnmiException.MissingKey()

        var stale: KnmiException? = null
        val recent = lastFetch?.takeIf {
            !force && lastFetchKey == apiKey && System.currentTimeMillis() - lastFetchAt < MIN_FETCH_INTERVAL_MS &&
                it.first.all(File::exists) && it.second?.exists() != false
        }
        val (radarFiles, nowcastFile) = try {
            recent ?: fetch(apiKey).also {
                lastFetch = it
                lastFetchKey = apiKey
                lastFetchAt = System.currentTimeMillis()
            }
        } catch (e: KnmiException) {
            // Netwerkfout of limiet: toon wat er nog in de cache staat. Een key-probleem melden we altijd.
            if (e !is KnmiException.Network && e !is KnmiException.RateLimited) throw e
            val cached = cachedFiles()
            if (cached.second == null) throw e
            stale = e
            cached
        }

        withContext(Dispatchers.Default) {
            build(radarFiles, nowcastFile, location).copy(staleReason = stale)
        }
    }

    /**
     * Alleen de neerslagverwachting op [location], zonder de radarbeelden van het afgelopen uur.
     * Bedoeld voor de widget: 1 lijstverzoek plus 1 download als er een nieuw bestand is.
     * Ruimt de cache niet op (dat doet [load]), zodat de app zijn radarbeelden houdt.
     * Bij een netwerkfout of limiet wordt het laatst opgeslagen bestand gebruikt.
     *
     * @return de punten, of null als de locatie buiten het radarbeeld valt.
     */
    suspend fun loadRain(apiKey: String?, location: GeoPoint): List<RainPoint>? = mutex.withLock {
        if (apiKey.isNullOrBlank()) throw KnmiException.MissingKey()

        val file = try {
            val name = api.latestFiles(KnmiDataset.NOWCAST, apiKey, 1).firstOrNull()?.filename
                ?: throw KnmiException.NoData()
            File(cacheDir, name).also { if (!it.exists()) api.download(KnmiDataset.NOWCAST, name, apiKey, it) }
        } catch (e: KnmiException) {
            if (e !is KnmiException.Network && e !is KnmiException.RateLimited) throw e
            cachedFiles().second ?: throw e
        }

        withContext(Dispatchers.Default) {
            val frames = RadarHdf5Parser.parse(file, location).frames
            if (frames.isEmpty() || frames.any { it.rainAtPoint == null }) null
            else frames.map { RainPoint(it.time, it.rainAtPoint!!) }
        }
    }

    private companion object {
        /** Nieuwe KNMI-bestanden verschijnen elke 5 minuten; vaker dan eens per minuut kijken heeft geen zin. */
        const val MIN_FETCH_INTERVAL_MS = 60_000L
    }

    private suspend fun fetch(apiKey: String): Pair<List<File>, File?> = coroutineScope {
        val radarList = async { api.latestFiles(KnmiDataset.RADAR, apiKey, historyFrames) }
        val nowcastList = async { api.latestFiles(KnmiDataset.NOWCAST, apiKey, 1) }

        val wanted = radarList.await().map { KnmiDataset.RADAR to it.filename } +
            nowcastList.await().map { KnmiDataset.NOWCAST to it.filename }

        val limit = Semaphore(4)
        wanted.map { (dataset, name) ->
            async {
                val target = File(cacheDir, name)
                if (!target.exists()) limit.withPermit { api.download(dataset, name, apiKey, target) }
            }
        }.awaitAll()

        // Opruimen: alles wat niet meer nodig is.
        val keep = wanted.map { it.second }.toSet()
        cacheDir.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
        radarCache.keys.retainAll(keep)

        val radar = wanted.filter { it.first == KnmiDataset.RADAR }.map { File(cacheDir, it.second) }
        val nowcast = wanted.firstOrNull { it.first == KnmiDataset.NOWCAST }?.let { File(cacheDir, it.second) }
        radar to nowcast
    }

    private fun cachedFiles(): Pair<List<File>, File?> {
        val files = cacheDir.listFiles()?.filter { it.name.endsWith(".h5") }.orEmpty()
        val radar = files.filter { it.name.contains("_RT_") }
        val nowcast = files.filter { it.name.contains("_FM_") }.maxByOrNull { it.name }
        return radar to nowcast
    }

    private fun build(radarFiles: List<File>, nowcastFile: File?, location: GeoPoint?): RadarData {
        val past = radarFiles.mapNotNull { file ->
            radarCache[file.name] ?: runCatching { RadarHdf5Parser.parse(file).frames.firstOrNull() }
                .getOrNull()?.also { radarCache[file.name] = it }
        }

        val nowcast = nowcastFile?.let { RadarHdf5Parser.parse(it, location) }
        val forecastFrames = nowcast?.frames.orEmpty()
        val forecastStart = forecastFrames.firstOrNull()?.time

        val frames = ArrayList<RadarFrame>()
        past.filter { forecastStart == null || it.time < forecastStart }
            .sortedBy { it.time }
            .forEach { frames += RadarFrame(it.time, isForecast = false, levels = it.levels) }
        val nowIndex: Int
        if (forecastFrames.isNotEmpty()) {
            // Beeld +0 van de nowcast is de actuele analyse, de rest is verwachting.
            nowIndex = frames.size
            forecastFrames.forEachIndexed { i, f -> frames += RadarFrame(f.time, isForecast = i > 0, levels = f.levels) }
        } else {
            nowIndex = frames.lastIndex
        }

        val grid = nowcast?.grid ?: radarFiles.firstNotNullOfOrNull {
            runCatching { RadarHdf5Parser.parse(it).grid }.getOrNull()
        } ?: throw KnmiException.NoData()

        val rain = if (location != null && forecastFrames.all { it.rainAtPoint != null } && forecastFrames.isNotEmpty()) {
            forecastFrames.map { RainPoint(it.time, it.rainAtPoint!!) }
        } else {
            null
        }

        return RadarData(grid, frames, nowIndex.coerceAtLeast(0), rain)
    }
}
