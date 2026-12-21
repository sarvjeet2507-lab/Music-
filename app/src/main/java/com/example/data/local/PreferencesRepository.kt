package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(name = "auraplay_prefs")

enum class AppThemeMode(val label: String, val shortLabel: String) {
    LIGHT("Light", "Light"),
    DARK("AMOLED Dark", "AMOLED"),
    SYSTEM("System", "System")
}

enum class PlaybackNetworkMode(val label: String, val shortLabel: String) {
    HYBRID("Online + Offline", "Hybrid"),
    ONLINE_ONLY("Online", "Online"),
    OFFLINE_ONLY("Offline", "Offline")
}

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val ecoBatteryMode: Boolean = true,
    val dynamicBlurEnabled: Boolean = true,
    val networkMode: PlaybackNetworkMode = PlaybackNetworkMode.HYBRID,
    val offlineOnlyMode: Boolean = false,
    val autoNextEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val repeatMode: Int = 0,
    val shuffleEnabled: Boolean = false,
    val soundQualityProfile: com.example.player.SoundQualityProfile = com.example.player.SoundQualityProfile.DOLBY_ATMOS_VISION_8K,
    val dolbyAtmosEnabled: Boolean = false,
    val smoothFadeEnabled: Boolean = true
)

data class LastPlaybackSnapshot(
    val trackId: String,
    val queueIds: List<String>,
    val positionMs: Long,
    val albumTitle: String?
)

class PreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.auraDataStore

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ECO_BATTERY = booleanPreferencesKey("eco_battery_mode")
        val DYNAMIC_BLUR = booleanPreferencesKey("dynamic_blur_enabled")
        val OFFLINE_ONLY = booleanPreferencesKey("offline_only_mode")
        val NETWORK_MODE = stringPreferencesKey("playback_network_mode")
        val AUTO_NEXT = booleanPreferencesKey("auto_next_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val REPEAT_MODE = intPreferencesKey("repeat_mode")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val SOUND_QUALITY_PROFILE = stringPreferencesKey("sound_quality_profile")
        val DOLBY_ATMOS_ENABLED = booleanPreferencesKey("dolby_atmos_enabled")
        val SMOOTH_FADE_ENABLED = booleanPreferencesKey("smooth_fade_enabled")
        val LAST_PLAYED_TRACK_ID = stringPreferencesKey("last_played_track_id")
        val LAST_PLAYED_QUEUE_IDS = stringPreferencesKey("last_played_queue_ids")
        val LAST_PLAYED_POSITION_MS = longPreferencesKey("last_played_position_ms")
        val LAST_PLAYED_ALBUM_TITLE = stringPreferencesKey("last_played_album_title")
    }

    val settingsFlow: Flow<UserSettings> = dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE]
        val parsedTheme = AppThemeMode.entries.firstOrNull { it.name == rawTheme } ?: AppThemeMode.LIGHT
        val rawSound = prefs[Keys.SOUND_QUALITY_PROFILE]
        val parsedSound = com.example.player.SoundQualityProfile.entries
            .firstOrNull { it.name == rawSound } ?: com.example.player.SoundQualityProfile.ULTRA_HD
        val legacyOffline = prefs[Keys.OFFLINE_ONLY] ?: false
        val rawNetworkMode = prefs[Keys.NETWORK_MODE]
        val parsedNetworkMode = PlaybackNetworkMode.entries
            .firstOrNull { it.name == rawNetworkMode }
            ?: if (legacyOffline) PlaybackNetworkMode.OFFLINE_ONLY else PlaybackNetworkMode.HYBRID
        UserSettings(
            themeMode = parsedTheme,
            ecoBatteryMode = prefs[Keys.ECO_BATTERY] ?: true,
            dynamicBlurEnabled = prefs[Keys.DYNAMIC_BLUR] ?: true,
            networkMode = parsedNetworkMode,
            offlineOnlyMode = parsedNetworkMode == PlaybackNetworkMode.OFFLINE_ONLY,
            autoNextEnabled = prefs[Keys.AUTO_NEXT] ?: true,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            repeatMode = prefs[Keys.REPEAT_MODE] ?: 0,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            soundQualityProfile = parsedSound,
            dolbyAtmosEnabled = prefs[Keys.DOLBY_ATMOS_ENABLED] ?: false,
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

    suspend fun setNetworkMode(mode: PlaybackNetworkMode) {
        dataStore.edit {
            it[Keys.NETWORK_MODE] = mode.name
            it[Keys.OFFLINE_ONLY] = (mode == PlaybackNetworkMode.OFFLINE_ONLY)
        }
    }

    suspend fun setOfflineOnlyMode(enabled: Boolean) {
        setNetworkMode(if (enabled) PlaybackNetworkMode.OFFLINE_ONLY else PlaybackNetworkMode.HYBRID)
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

    suspend fun setDolbyAtmosEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DOLBY_ATMOS_ENABLED] = enabled }
    }

    suspend fun setSmoothFadeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SMOOTH_FADE_ENABLED] = enabled }
    }

    suspend fun saveLastPlayback(
        trackId: String,
        queueIds: List<String>,
        positionMs: Long,
        albumTitle: String?
    ) {
        val compactQueue = queueIds.distinct().take(40).joinToString(",")
        dataStore.edit { prefs ->
            prefs[Keys.LAST_PLAYED_TRACK_ID] = trackId
            prefs[Keys.LAST_PLAYED_QUEUE_IDS] = compactQueue
            prefs[Keys.LAST_PLAYED_POSITION_MS] = positionMs.coerceAtLeast(0L)
            if (!albumTitle.isNullOrBlank()) {
                prefs[Keys.LAST_PLAYED_ALBUM_TITLE] = albumTitle
            } else {
                prefs.remove(Keys.LAST_PLAYED_ALBUM_TITLE)
            }
        }
    }

    suspend fun getLastPlaybackSnapshot(): LastPlaybackSnapshot? {
        val prefs = dataStore.data.first()
        val trackId = prefs[Keys.LAST_PLAYED_TRACK_ID]?.trim().orEmpty()
        if (trackId.isEmpty()) return null
        val queueIds = prefs[Keys.LAST_PLAYED_QUEUE_IDS]
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val positionMs = prefs[Keys.LAST_PLAYED_POSITION_MS] ?: 0L
        val albumTitle = prefs[Keys.LAST_PLAYED_ALBUM_TITLE]
        return LastPlaybackSnapshot(
            trackId = trackId,
            queueIds = queueIds,
            positionMs = positionMs.coerceAtLeast(0L),
            albumTitle = albumTitle
        )
    }
}
