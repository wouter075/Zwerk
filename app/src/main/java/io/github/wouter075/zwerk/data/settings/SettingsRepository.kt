package io.github.wouter075.zwerk.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import io.github.wouter075.zwerk.BuildConfig

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private val knmiKey = stringPreferencesKey("knmi_api_key")

    /** De key die de gebruiker zelf heeft ingevuld (leeg als er geen is). */
    val userKnmiKey: Flow<String> = context.dataStore.data.map { it[knmiKey].orEmpty() }

    /** De key die de app gebruikt: die van de gebruiker, of in debug-builds de key uit local.properties. */
    val effectiveKnmiKey: Flow<String?> = userKnmiKey.map { key ->
        key.ifBlank { BuildConfig.KNMI_DEV_KEY }.ifBlank { null }
    }

    suspend fun setKnmiKey(key: String) {
        context.dataStore.edit { it[knmiKey] = key.trim() }
    }
}
