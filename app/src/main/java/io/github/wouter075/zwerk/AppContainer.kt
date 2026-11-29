package io.github.wouter075.zwerk

import android.content.Context
import kotlinx.serialization.json.Json
import io.github.wouter075.zwerk.data.knmi.KnmiApi
import io.github.wouter075.zwerk.data.knmi.RadarRepository
import io.github.wouter075.zwerk.data.location.LocationRepository
import io.github.wouter075.zwerk.data.openmeteo.ForecastRepository
import io.github.wouter075.zwerk.data.settings.SettingsRepository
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
