package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(name = "auraplay_prefs")

enum class AppThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System")
}

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val ecoBatteryMode: Boolean = true,
    val dynamicBlurEnabled: Boolean = true,
    val offlineOnlyMode: Boolean = false,
    val autoNextEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: Int = 0,
    val shuffleEnabled: Boolean = false,
    val soundQualityProfile: com.example.player.SoundQualityProfile = com.example.player.SoundQualityProfile.ULTRA_SMOOTH,
    val smoothFadeEnabled: Boolean = true
)

class PreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.auraDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ECO_BATTERY = booleanPreferencesKey("eco_battery_mode")
        val DYNAMIC_BLUR = booleanPreferencesKey("dynamic_blur_enabled")
        val OFFLINE_ONLY = booleanPreferencesKey("offline_only_mode")
        val AUTO_NEXT = booleanPreferencesKey("auto_next_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val REPEAT_MODE = intPreferencesKey("repeat_mode")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val SOUND_QUALITY_PROFILE = stringPreferencesKey("sound_quality_profile")
        val SMOOTH_FADE_ENABLED = booleanPreferencesKey("smooth_fade_enabled")
    }

    val settingsFlow: Flow<UserSettings> = dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE]
        val parsedTheme = AppThemeMode.entries.firstOrNull { it.name == rawTheme } ?: AppThemeMode.LIGHT
        val rawSound = prefs[Keys.SOUND_QUALITY_PROFILE]
        val parsedSound = com.example.player.SoundQualityProfile.entries
            .firstOrNull { it.name == rawSound } ?: com.example.player.SoundQualityProfile.ULTRA_SMOOTH
        UserSettings(
            themeMode = parsedTheme,
            ecoBatteryMode = prefs[Keys.ECO_BATTERY] ?: true,
            dynamicBlurEnabled = prefs[Keys.DYNAMIC_BLUR] ?: true,
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY] ?: false,
            autoNextEnabled = prefs[Keys.AUTO_NEXT] ?: true,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            repeatMode = prefs[Keys.REPEAT_MODE] ?: 0,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            soundQualityProfile = parsedSound,
            smoothFadeEnabled = prefs[Keys.SMOOTH_FADE_ENABLED] ?: true
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setEcoBatteryMode(enabled: Boolean) {
        dataStore.edit { it[Keys.ECO_BATTERY] = enabled }
    }

    suspend fun setDynamicBlurEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_BLUR] = enabled }
    }

    suspend fun setOfflineOnlyMode(enabled: Boolean) {
        dataStore.edit { it[Keys.OFFLINE_ONLY] = enabled }
    }

    suspend fun setAutoNextEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_NEXT] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setRepeatMode(mode: Int) {
        dataStore.edit { it[Keys.REPEAT_MODE] = mode }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setSoundQualityProfile(profile: com.example.player.SoundQualityProfile) {
        dataStore.edit { it[Keys.SOUND_QUALITY_PROFILE] = profile.name }
    }

    suspend fun setSmoothFadeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SMOOTH_FADE_ENABLED] = enabled }
    }
}
