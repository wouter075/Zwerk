package nl.zwerk

import android.content.Context
import kotlinx.serialization.json.Json
import nl.zwerk.data.knmi.KnmiApi
import nl.zwerk.data.knmi.RadarRepository
import nl.zwerk.data.location.LocationRepository
import nl.zwerk.data.openmeteo.ForecastRepository
import nl.zwerk.data.settings.SettingsRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Eenvoudige handmatige dependency injection: één instantie per app. */
class AppContainer(context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("User-Agent", "Zwerk/${BuildConfig.VERSION_NAME} (Android; open source)")
                    .build(),
            )
        }
        .build()

    val knmiApi = KnmiApi(httpClient, json)
    val radarRepository = RadarRepository(knmiApi, context.cacheDir)
    val forecastRepository = ForecastRepository(httpClient, json)
    val locationRepository = LocationRepository(context)
    val settingsRepository = SettingsRepository(context)
}
