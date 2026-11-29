package io.github.wouter075.zwerk

import android.app.Application
import org.maplibre.android.MapLibre

class ZwerkApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // MapLibre zonder API-key; OpenFreeMap heeft geen key nodig.
        MapLibre.getInstance(this)
    }
}
