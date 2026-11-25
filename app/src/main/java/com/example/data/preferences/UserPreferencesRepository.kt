package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.FlashbackPreferences
import com.example.model.TemporalOverlayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.flashbackDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "flashback_ui_prefs"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val OVERLAY_OPACITY = floatPreferencesKey("overlay_opacity")
        val OVERLAY_MODE = stringPreferencesKey("overlay_mode")
        val SEPIA_TINT = booleanPreferencesKey("sepia_tint")
    }

    val preferencesFlow: Flow<FlashbackPreferences> = context.flashbackDataStore.data.map { prefs ->
        val opacity = prefs[Keys.OVERLAY_OPACITY] ?: 0.72f
        val modeName = prefs[Keys.OVERLAY_MODE] ?: TemporalOverlayMode.PORTAL.name
        val mode = TemporalOverlayMode.entries.firstOrNull { it.name == modeName }
            ?: TemporalOverlayMode.PORTAL
        val sepia = prefs[Keys.SEPIA_TINT] ?: true
        FlashbackPreferences(
            overlayOpacity = opacity.coerceIn(0.15f, 1.0f),
            overlayMode = mode,
            sepiaTintEnabled = sepia
        )
    }

    suspend fun updateOpacity(opacity: Float) {
        context.flashbackDataStore.edit { it[Keys.OVERLAY_OPACITY] = opacity.coerceIn(0.15f, 1.0f) }
    }

    suspend fun updateOverlayMode(mode: TemporalOverlayMode) {
        context.flashbackDataStore.edit { it[Keys.OVERLAY_MODE] = mode.name }
    }

    suspend fun updateSepiaTint(enabled: Boolean) {
        context.flashbackDataStore.edit { it[Keys.SEPIA_TINT] = enabled }
    }
}
