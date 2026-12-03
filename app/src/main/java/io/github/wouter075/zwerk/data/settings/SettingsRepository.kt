package io.github.wouter075.zwerk.data.settings

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import io.github.wouter075.zwerk.BuildConfig
import io.github.wouter075.zwerk.domain.GeoPoint
import io.github.wouter075.zwerk.domain.WidgetStyle
import io.github.wouter075.zwerk.domain.WidgetTextColor

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private val knmiKey = stringPreferencesKey("knmi_api_key")
    private val lastLat = doublePreferencesKey("last_lat")
    private val lastLon = doublePreferencesKey("last_lon")
    private val widgetTransparency = intPreferencesKey("widget_transparency")
    private val widgetTextColor = stringPreferencesKey("widget_text_color")

    /** De key die de gebruiker zelf heeft ingevuld (leeg als er geen is). */
    val userKnmiKey: Flow<String> = context.dataStore.data.map { it[knmiKey].orEmpty() }

    /** De key die de app gebruikt: die van de gebruiker, of in debug-builds de key uit local.properties. */
    val effectiveKnmiKey: Flow<String?> = userKnmiKey.map { key ->
        key.ifBlank { BuildConfig.KNMI_DEV_KEY }.ifBlank { null }
    }

    /**
     * De laatste echte locatie die de app heeft bepaald, of null als die er nog niet is.
     * De widget gebruikt deze, zodat er geen locatietoestemming op de achtergrond nodig is.
     */
    val lastLocation: Flow<GeoPoint?> = context.dataStore.data.map { prefs ->
        val lat = prefs[lastLat]
        val lon = prefs[lastLon]
        if (lat != null && lon != null) GeoPoint(lat, lon) else null
    }

    val widgetStyle: Flow<WidgetStyle> = context.dataStore.data.map { prefs ->
        WidgetStyle(
            transparency = (prefs[widgetTransparency] ?: 0).coerceIn(0, 100),
            textColor = WidgetTextColor.entries.find { it.name == prefs[widgetTextColor] } ?: WidgetTextColor.THEME,
        )
    }

    suspend fun setWidgetTransparency(percent: Int) {
        context.dataStore.edit { it[widgetTransparency] = percent.coerceIn(0, 100) }
    }

    suspend fun setWidgetTextColor(color: WidgetTextColor) {
        context.dataStore.edit { it[widgetTextColor] = color.name }
    }

    suspend fun setKnmiKey(key: String) {
        context.dataStore.edit { it[knmiKey] = key.trim() }
    }

    suspend fun setLastLocation(point: GeoPoint) {
        context.dataStore.edit {
            it[lastLat] = point.lat
            it[lastLon] = point.lon
        }
    }
}
