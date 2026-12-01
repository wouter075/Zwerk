package io.github.wouter075.zwerk.ui.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import io.github.wouter075.zwerk.data.knmi.KnmiException
import io.github.wouter075.zwerk.data.knmi.RadarRepository
import io.github.wouter075.zwerk.data.settings.SettingsRepository
import io.github.wouter075.zwerk.domain.RainPoint
import io.github.wouter075.zwerk.domain.UserLocation
import java.time.Instant

/** Haalt de gegevens voor de widget op, bewaart ze en tekent de widget opnieuw. */
class WidgetUpdater(
    private val context: Context,
    private val store: WidgetRainStore,
    private val radar: RadarRepository,
    private val settings: SettingsRepository,
) {
    fun snapshot(): WidgetSnapshot? = store.read()

    /** Volledige verversing, voor de worker en de ververs-knop. */
    suspend fun refresh() {
        val key = settings.effectiveKnmiKey.first()
        val saved = settings.lastLocation.first()
        val previous = withContext(Dispatchers.IO) { store.read() }

        val next = if (key == null) {
            WidgetSnapshot(problem = WidgetSnapshot.Problem.NO_KEY)
        } else {
            try {
                val rain = radar.loadRain(key, saved ?: UserLocation.DE_BILT)
                if (rain == null) WidgetSnapshot(problem = WidgetSnapshot.Problem.OUTSIDE_AREA)
                else WidgetSnapshot.of(rain, Instant.now(), isFallback = saved == null)
            } catch (e: KnmiException) {
                failed(previous, e.message)
            } catch (e: Exception) {
                failed(previous, "Neerslagverwachting kon niet worden gelezen.")
            }
        }
        publish(next)
    }

    /** De app heeft zelf net verse gegevens voor de echte locatie: die meteen in de widget zetten. */
    suspend fun publishFromApp(rain: List<RainPoint>) {
        publish(WidgetSnapshot.of(rain, Instant.now(), isFallback = false))
    }

    private fun failed(previous: WidgetSnapshot?, message: String?) =
        (previous ?: WidgetSnapshot()).copy(problem = WidgetSnapshot.Problem.FAILED, message = message)

    private suspend fun publish(snapshot: WidgetSnapshot) {
        withContext(Dispatchers.IO) { store.write(snapshot) }
        RainWidget().updateAll(context)
    }
}
