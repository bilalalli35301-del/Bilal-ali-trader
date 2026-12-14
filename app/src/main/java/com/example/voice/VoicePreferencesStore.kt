package com.example.voice

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.voiceDataStore by preferencesDataStore(name = "bilal_voice_settings")

data class VoiceSettingsState(
    val enabled: Boolean = true,
    val speed: Float = 1.0f,
    val volume: Float = 1.0f
)

class VoicePreferencesStore(private val context: Context) {

    private val keyEnabled = booleanPreferencesKey("voice_enabled")
    private val keySpeed = floatPreferencesKey("voice_speed")
    private val keyVolume = floatPreferencesKey("voice_volume")

    val settingsFlow: Flow<VoiceSettingsState> = context.voiceDataStore.data.map { prefs ->
        VoiceSettingsState(
            enabled = prefs[keyEnabled] ?: true,
            speed = (prefs[keySpeed] ?: 1.0f).coerceIn(0.6f, 1.5f),
            volume = (prefs[keyVolume] ?: 1.0f).coerceIn(0.0f, 1.0f)
        )
    }

    suspend fun saveSettings(enabled: Boolean, speed: Float, volume: Float) {
        context.voiceDataStore.edit { prefs ->
            prefs[keyEnabled] = enabled
            prefs[keySpeed] = speed.coerceIn(0.6f, 1.5f)
            prefs[keyVolume] = volume.coerceIn(0.0f, 1.0f)
        }
    }
}
