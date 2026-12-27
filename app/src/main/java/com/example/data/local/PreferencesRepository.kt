package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.EqPresets
import com.example.data.model.EqualizerSettings
import com.example.data.model.RepeatMode
import com.example.ui.theme.AppThemeId
import com.example.ui.theme.LyricsScale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "alunan_prefs")

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val LYRICS_SCALE = stringPreferencesKey("lyrics_scale")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_ID = stringPreferencesKey("eq_preset_id")
        val EQ_BANDS = stringPreferencesKey("eq_bands_db")
        val EQ_BASS = intPreferencesKey("eq_bass_boost")
        val EQ_VIRTUALIZER = intPreferencesKey("eq_virtualizer")
        val SHUFFLE = booleanPreferencesKey("shuffle_enabled")
        val REPEAT = stringPreferencesKey("repeat_mode")
    }

    val themeId: Flow<AppThemeId> = context.dataStore.data.map { prefs ->
        AppThemeId.fromId(prefs[Keys.THEME_ID])
    }

    val lyricsScale: Flow<LyricsScale> = context.dataStore.data.map { prefs ->
        LyricsScale.fromId(prefs[Keys.LYRICS_SCALE])
    }

    val equalizerSettings: Flow<EqualizerSettings> = context.dataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS]
        val parsedBands = rawBands?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 5 }
            ?: EqPresets.Normal.bandsDb
        EqualizerSettings(
            enabled = prefs[Keys.EQ_ENABLED] ?: true,
            presetId = prefs[Keys.EQ_PRESET_ID] ?: EqPresets.Normal.id,
            bandLevelsDb = parsedBands,
            bassBoostStrength = prefs[Keys.EQ_BASS] ?: 0,
            virtualizerStrength = prefs[Keys.EQ_VIRTUALIZER] ?: 0
        )
    }

    val shuffleEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHUFFLE] ?: false }

    val repeatMode: Flow<RepeatMode> = context.dataStore.data.map { prefs ->
        runCatching { RepeatMode.valueOf(prefs[Keys.REPEAT] ?: RepeatMode.OFF.name) }
            .getOrDefault(RepeatMode.OFF)
    }

    suspend fun setTheme(themeId: AppThemeId) {
        context.dataStore.edit { it[Keys.THEME_ID] = themeId.id }
    }

    suspend fun setLyricsScale(scale: LyricsScale) {
        context.dataStore.edit { it[Keys.LYRICS_SCALE] = scale.id }
    }

    suspend fun saveEqualizer(settings: EqualizerSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = settings.enabled
            prefs[Keys.EQ_PRESET_ID] = settings.presetId
            prefs[Keys.EQ_BANDS] = settings.bandLevelsDb.joinToString(",")
            prefs[Keys.EQ_BASS] = settings.bassBoostStrength.coerceIn(0, 1000)
            prefs[Keys.EQ_VIRTUALIZER] = settings.virtualizerStrength.coerceIn(0, 1000)
        }
    }

    suspend fun setShuffle(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHUFFLE] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatMode) {
        context.dataStore.edit { it[Keys.REPEAT] = mode.name }
    }
}
