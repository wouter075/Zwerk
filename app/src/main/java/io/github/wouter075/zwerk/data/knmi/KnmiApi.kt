package io.github.wouter075.zwerk.data.knmi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException

enum class KnmiDataset(val id: String, val version: String) {
    /** Actuele radar (gecorrigeerd met regenmeters), 1 beeld per 5 minuten. */
    RADAR("nl_rdr_data_rtcor_5m", "1.0"),

    /** Neerslagverwachting: 25 beelden van +0 t/m +120 minuten. */
    NOWCAST("radar_forecast", "2.0"),
}

sealed class KnmiException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class MissingKey : KnmiException("Geen KNMI API-key ingesteld.")
    class InvalidKey : KnmiException("De KNMI API-key is ongeldig of verlopen.")
    class RateLimited : KnmiException("Het KNMI-limiet voor deze key is bereikt. Probeer het later opnieuw.")
    class Network(cause: Throwable) : KnmiException("Geen verbinding met het KNMI.", cause)
    class Http(code: Int) : KnmiException("KNMI gaf een fout terug (HTTP $code).")
    class NoData : KnmiException("Er zijn op dit moment geen radarbeelden beschikbaar.")
}

@Serializable
data class KnmiFile(val filename: String, val size: Long = 0, val created: String? = null)

@Serializable
private data class FileListResponse(val files: List<KnmiFile> = emptyList())

@Serializable
private data class DownloadUrlResponse(val temporaryDownloadUrl: String)

/**
 * Minimale client voor de KNMI Open Data API.
 * Documentatie: https://developer.dataplatform.knmi.nl/open-data-api
 */
class KnmiApi(
    private val client: OkHttpClient,
    private val json: Json,
    private val baseUrl: String = "https://api.dataplatform.knmi.nl/open-data/v1",
) {
    /** De nieuwste [count] bestanden van een dataset, nieuwste eerst. */
    suspend fun latestFiles(dataset: KnmiDataset, apiKey: String, count: Int): List<KnmiFile> {
        val url = "$baseUrl/datasets/${dataset.id}/versions/${dataset.version}/files".toHttpUrl().newBuilder()
            .addQueryParameter("maxKeys", count.toString())
            .addQueryParameter("orderBy", "filename")
            .addQueryParameter("sorting", "desc")
            .build()
        val body = call(Request.Builder().url(url).header("Authorization", apiKey).build())
        return json.decodeFromString<FileListResponse>(body).files
    }

    /** Download een bestand naar [target] (eerst naar een tijdelijk bestand, daarna hernoemd). */
    suspend fun download(dataset: KnmiDataset, filename: String, apiKey: String, target: File) {
        val url = "$baseUrl/datasets/${dataset.id}/versions/${dataset.version}/files/$filename/url"
        val body = call(Request.Builder().url(url).header("Authorization", apiKey).build())
        val downloadUrl = json.decodeFromString<DownloadUrlResponse>(body).temporaryDownloadUrl

        withContext(Dispatchers.IO) {
            val tmp = File(target.parentFile, target.name + ".part")
            try {
                client.newCall(Request.Builder().url(downloadUrl).build()).execute().use { resp ->
                    checkStatus(resp)
                    tmp.outputStream().use { out -> resp.body.byteStream().copyTo(out) }
                }
                if (!tmp.renameTo(target)) throw IOException("Kon ${target.name} niet opslaan")
            } catch (e: IOException) {
                tmp.delete()
                throw KnmiException.Network(e)
            }
        }
    }

    private suspend fun call(request: Request): String = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { resp ->
                checkStatus(resp)
                resp.body.string()
            }
        } catch (e: IOException) {
            throw KnmiException.Network(e)
        }
    }

    private fun checkStatus(resp: Response) {
        when {
            resp.isSuccessful -> Unit
            resp.code == 401 || resp.code == 403 -> throw KnmiException.InvalidKey()
            resp.code == 429 -> throw KnmiException.RateLimited()
            else -> throw KnmiException.Http(resp.code)
        }
    }
}
