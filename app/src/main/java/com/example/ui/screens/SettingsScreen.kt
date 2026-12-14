package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppThemeMode
import com.example.player.RepeatModeState
import com.example.player.SoundQualityProfile
import com.example.ui.components.GlassPanel
import com.example.ui.components.formatAlbumDuration
import com.example.ui.components.formatBytesMb
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.viewmodel.MusicUiState
import kotlin.math.abs

@Composable
fun SettingsScreen(
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onRefreshCatalog: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDynamicBlur: (Boolean) -> Unit,
    onSelectSoundQuality: (SoundQualityProfile) -> Unit,
    onToggleSmoothFade: (Boolean) -> Unit,
    onConnectSpotify: () -> Unit,
    onSyncSpotify: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onToggleAutoNext: (Boolean) -> Unit,
    onToggleShuffle: (Boolean) -> Unit,
    onSelectRepeatMode: (RepeatModeState) -> Unit,
    onSelectPlaybackSpeed: (Float) -> Unit,
    onSelectSleepTimer: (Int) -> Unit,
    onToggleEcoBattery: (Boolean) -> Unit,
    onToggleOfflineOnly: (Boolean) -> Unit,
    onImportLocalAudio: () -> Unit,
    onOpenAddAudioDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val settings = uiState.settings
    val playback = uiState.playback
    val totalOfflineMs = uiState.offlineTracks.sumOf { it.durationMs }
    val refreshRotation = if (uiState.isLoadingCatalog) {
        val spinTransition = rememberInfiniteTransition(label = "settingsRefreshSpin")
        val angle by spinTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "settingsRefreshDeg"
        )
        angle
    } else 0f

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomInsetPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Settings Header
        item(key = "settings_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_screen_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Refresh, theme, battery saver, add audio & ultra-smooth DSP",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = null,
                    tint = colors.accentPrimary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Quick Controls Card (Refresh, Theme, Charging/Eco Battery, Plus/Add Audio moved from Home)
        item(key = "settings_quick_controls_card") {
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassMedium,
                accentBorder = colors.accentPrimary.copy(alpha = 0.65f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Quick Controls",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 1. Refresh Music
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_refresh_music_button"),
                            shape = RoundedCornerShape(18.dp),
                            tintColor = colors.accentPrimary.copy(alpha = 0.16f),
                            accentBorder = colors.accentPrimary.copy(alpha = 0.55f),
                            onClick = onRefreshCatalog
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh fresh music",
                                    tint = colors.accentPrimary,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .rotate(if (uiState.isLoadingCatalog) refreshRotation else 0f)
                                )
                                Text(
                                    text = if (uiState.isLoadingCatalog) "Loading" else "Refresh",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // 2. Theme Cycle
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_quick_theme_cycle"),
                            shape = RoundedCornerShape(18.dp),
                            tintColor = colors.glassSubtle,
                            accentBorder = colors.accentPrimary.copy(alpha = 0.45f),
                            onClick = {
                                val modes = AppThemeMode.entries
                                val next = modes[(modes.indexOf(settings.themeMode) + 1) % modes.size]
                                onSelectThemeMode(next)
                            }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Sparkles,
                                    contentDescription = "Switch Theme",
                                    tint = colors.accentPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = settings.themeMode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // 3. Charging / Eco Battery Saver
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_quick_eco_toggle"),
                            shape = RoundedCornerShape(18.dp),
                            tintColor = if (settings.ecoBatteryMode) {
                                colors.accentEmerald.copy(alpha = 0.20f)
                            } else colors.glassSubtle,
                            accentBorder = if (settings.ecoBatteryMode) colors.accentEmerald else null,
                            onClick = { onToggleEcoBattery(!settings.ecoBatteryMode) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = AuraIcons.BatteryEco,
                                    contentDescription = "Toggle Battery Saver",
                                    tint = if (settings.ecoBatteryMode) colors.accentEmerald else colors.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (settings.ecoBatteryMode) "Eco On" else "Eco Off",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (settings.ecoBatteryMode) colors.accentEmerald else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // 4. Plus / Add Audio
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_quick_add_audio"),
                            shape = RoundedCornerShape(18.dp),
                            tintColor = colors.accentPrimary.copy(alpha = 0.16f),
                            accentBorder = colors.accentPrimary.copy(alpha = 0.55f),
                            onClick = onOpenAddAudioDialog
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Add local audio or stream URL",
                                    tint = colors.accentPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Add Audio",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 0. Ultra-Smooth Sound Quality & Audio Mastering Card
        item(key = "settings_sound_quality_card") {
            val activeProfile = settings.soundQualityProfile
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassMedium,
                accentBorder = colors.accentPrimary.copy(alpha = 0.65f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AuraIcons.SoundWave,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                        Column {
                            Text(
                                text = "Ultra-Smooth Sound Quality",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "32-bit float PCM mastering • ${activeProfile.description}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SoundQualityProfile.entries, key = { it.name }) { profile ->
                            val selected = activeProfile == profile
                            GlassPanel(
                                modifier = Modifier.testTag("settings_sound_${profile.name.lowercase()}"),
                                shape = RoundedCornerShape(16.dp),
                                tintColor = if (selected) colors.accentPrimary.copy(alpha = 0.22f) else colors.glassSubtle,
                                accentBorder = if (selected) colors.accentPrimary else null,
                                onClick = { onSelectSoundQuality(profile) }
                            ) {
                                Text(
                                    text = profile.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.accentPrimary else colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    SettingsSwitchRow(
                        title = "Ultra-Smooth Audio Fade",
                        subtitle = "Silky 180ms volume ramp on Play & Pause with zero audio clicks or pops",
                        checked = settings.smoothFadeEnabled,
                        onCheckedChange = onToggleSmoothFade,
                        accentColor = colors.accentEmerald,
                        testTag = "settings_smooth_fade_switch"
                    )
                }
            }
        }

        // 0b. Spotify Catalog & Account Sync Card
        item(key = "settings_spotify_card") {
            val spotify = uiState.spotifySession
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassMedium,
                accentBorder = colors.accentEmerald.copy(alpha = 0.6f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AuraIcons.SpotifyWaves,
                            contentDescription = null,
                            tint = colors.accentEmerald,
                            modifier = Modifier.size(21.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Spotify & Full Catalog Sync",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = when {
                                    spotify.isConnected -> "Connected as ${spotify.displayName.ifBlank { "Spotify Listener" }} • ${uiState.spotifySavedTracks.size} Liked & ${uiState.spotifyPlaylists.size} Playlists"
                                    spotify.isConfigured -> "Full-length Spotify Alternative catalog is already active! Optionally sign in to sync Spotify Liked Songs & Playlists."
                                    else -> "Full-length Spotify Alternative catalog (Old/New Hindi, Bhojpuri, Punjabi, Haryanvi & Global) is active with zero sign-in. Optional: set SPOTIFY_CLIENT_ID in Secrets panel to link Spotify."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    if (spotify.isConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassPanel(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_spotify_sync_button"),
                                shape = RoundedCornerShape(16.dp),
                                tintColor = colors.accentEmerald.copy(alpha = 0.18f),
                                accentBorder = colors.accentEmerald,
                                onClick = { if (!uiState.isSyncingSpotify) onSyncSpotify() }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 11.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (uiState.isSyncingSpotify) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = colors.accentEmerald,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = if (uiState.isSyncingSpotify) "Syncing…" else "Sync Library",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.accentEmerald
                                    )
                                }
                            }

                            GlassPanel(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_spotify_disconnect_button"),
                                shape = RoundedCornerShape(16.dp),
                                tintColor = colors.glassStrong,
                                onClick = onDisconnectSpotify
                            ) {
                                Text(
                                    text = "Disconnect",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textSecondary,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(vertical = 11.dp)
                                )
                            }
                        }
                    } else {
                        GlassPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_spotify_connect_button"),
                            shape = RoundedCornerShape(16.dp),
                            tintColor = colors.accentEmerald.copy(alpha = 0.18f),
                            accentBorder = colors.accentEmerald,
                            onClick = onConnectSpotify
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = AuraIcons.SpotifyWaves,
                                    contentDescription = null,
                                    tint = colors.accentEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Connect Spotify Account",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accentEmerald
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1. Appearance & Water Liquid Glass Theme Card
        item(key = "settings_appearance_card") {
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassMedium,
                accentBorder = colors.accentPrimary.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AuraIcons.Sparkles,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Appearance & Theme",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Water Liquid Glass in Light, Dark, or System mode",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppThemeMode.entries.forEach { mode ->
                            val selected = settings.themeMode == mode
                            GlassPanel(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_theme_${mode.name.lowercase()}"),
                                shape = RoundedCornerShape(16.dp),
                                tintColor = if (selected) {
                                    colors.accentPrimary.copy(alpha = 0.22f)
                                } else colors.glassSubtle,
                                accentBorder = if (selected) colors.accentPrimary else null,
                                onClick = { onSelectThemeMode(mode) }
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) colors.accentPrimary else colors.textSecondary,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(vertical = 12.dp)
                                )
                            }
                        }
                    }

                    SettingsSwitchRow(
                        title = "Water Liquid Glass & Caustics",
                        subtitle = "Hardware blur & fluid reflections (auto-pauses when idle or Power Saver is on)",
                        checked = settings.dynamicBlurEnabled,
                        onCheckedChange = onToggleDynamicBlur,
                        accentColor = colors.accentPrimary,
                        testTag = "settings_dynamic_blur_switch"
                    )
                }
            }
        }

        // 2. Playback Controls Card (Auto-Next, Speed, Shuffle, Repeat, Sleep Timer)
        item(key = "settings_playback_card") {
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassMedium,
                accentBorder = colors.accentEmerald.copy(alpha = 0.5f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AuraIcons.MusicNote,
                            contentDescription = null,
                            tint = colors.accentEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Playback Controls",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                    }

                    SettingsSwitchRow(
                        title = "Auto-Next Play",
                        subtitle = "Automatically play the next song in the album or queue",
                        checked = settings.autoNextEnabled,
                        onCheckedChange = onToggleAutoNext,
                        accentColor = colors.accentPrimary,
                        testTag = "settings_auto_next_switch"
                    )

                    SettingsSwitchRow(
                        title = "Shuffle Playback",
                        subtitle = "Randomize song order across albums and playlists",
                        checked = playback.shuffleEnabled,
                        onCheckedChange = onToggleShuffle,
                        accentColor = colors.accentEmerald,
                        testTag = "settings_shuffle_switch"
                    )

                    // Playback Speed Selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Playback Speed",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        val speeds = listOf(0.75f to "0.75x", 1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            speeds.forEach { (speedVal, label) ->
                                val isActive = abs(playback.playbackSpeed - speedVal) < 0.05f
                                GlassPanel(
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_speed_${label.replace(".", "_")}"),
                                    shape = RoundedCornerShape(14.dp),
                                    tintColor = if (isActive) colors.accentPrimary.copy(alpha = 0.22f) else colors.glassSubtle,
                                    accentBorder = if (isActive) colors.accentPrimary else null,
                                    onClick = { onSelectPlaybackSpeed(speedVal) }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isActive) colors.accentPrimary else colors.textSecondary,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Repeat Mode Selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Repeat Mode",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        val repeatOptions = listOf(
                            RepeatModeState.OFF to "Off",
                            RepeatModeState.ALL to "Repeat All",
                            RepeatModeState.ONE to "Repeat One"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            repeatOptions.forEach { (mode, label) ->
                                val isActive = playback.repeatMode == mode
                                GlassPanel(
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_repeat_${mode.name.lowercase()}"),
                                    shape = RoundedCornerShape(14.dp),
                                    tintColor = if (isActive) colors.accentEmerald.copy(alpha = 0.22f) else colors.glassSubtle,
                                    accentBorder = if (isActive) colors.accentEmerald else null,
                                    onClick = { onSelectRepeatMode(mode) }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isActive) colors.accentEmerald else colors.textSecondary,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Sleep Timer Selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Timer,
                                    contentDescription = null,
                                    tint = colors.accentCoral,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.sleep_timer_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                            }
                            if (playback.sleepTimerRemainingMs > 0L) {
                                Text(
                                    text = "Stops in ${formatTimeMs(playback.sleepTimerRemainingMs)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accentCoral
                                )
                            }
                        }

                        val timerOptions = listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            timerOptions.forEach { (mins, label) ->
                                val isActive = (mins == 0 && playback.sleepTimerRemainingMs == 0L) ||
                                    (mins > 0 && playback.sleepTimerRemainingMs > 0L &&
                                        ((playback.sleepTimerRemainingMs + 59_000L) / 60_000L).toInt() in (mins - 14)..mins)
                                GlassPanel(
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_sleep_timer_$mins"),
                                    shape = RoundedCornerShape(14.dp),
                                    tintColor = if (isActive) colors.accentCoral.copy(alpha = 0.22f) else colors.glassSubtle,
                                    accentBorder = if (isActive) colors.accentCoral else null,
                                    onClick = { onSelectSleepTimer(mins) }
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isActive) colors.accentCoral else colors.textSecondary,
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .padding(vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Battery & Data Engine Card
        item(key = "settings_battery_card") {
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassSubtle,
                accentBorder = colors.accentPrimary.copy(alpha = 0.5f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AuraIcons.BatteryEco,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.battery_engine_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                    }

                    SettingsSwitchRow(
                        title = "Eco Battery Mode (DSP Offload)",
                        subtitle = "Offloads background audio decoding to low-power DSP & reduces radio wakeups",
                        checked = settings.ecoBatteryMode,
                        onCheckedChange = onToggleEcoBattery,
                        accentColor = colors.accentEmerald,
                        testTag = "settings_eco_battery_switch"
                    )

                    SettingsSwitchRow(
                        title = "Offline-Only Mode",
                        subtitle = "Play exclusively from Download List with zero mobile data",
                        checked = settings.offlineOnlyMode,
                        onCheckedChange = onToggleOfflineOnly,
                        accentColor = colors.accentAmber,
                        testTag = "settings_offline_only_switch"
                    )
                }
            }
        }

        // 4. Storage & Audio Sources Card
        item(key = "settings_storage_card") {
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassSubtle,
                accentBorder = colors.accentEmerald.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Library & Offline Storage",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${uiState.offlineTracks.size} saved songs • ${formatAlbumDuration(totalOfflineMs)} • ${formatBytesMb(uiState.offlineStorageBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        Icon(
                            imageVector = AuraIcons.OfflinePin,
                            contentDescription = null,
                            tint = colors.accentEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_import_audio_button"),
                            shape = RoundedCornerShape(16.dp),
                            tintColor = colors.accentEmerald.copy(alpha = 0.16f),
                            accentBorder = colors.accentEmerald.copy(alpha = 0.65f),
                            onClick = onImportLocalAudio
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = AuraIcons.FolderAudio,
                                    contentDescription = null,
                                    tint = colors.accentEmerald,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Import Audio",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accentEmerald
                                )
                            }
                        }

                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_add_url_button"),
                            shape = RoundedCornerShape(16.dp),
                            tintColor = colors.glassStrong,
                            onClick = onOpenAddAudioDialog
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = AuraIcons.LinkStream,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Add Stream",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color,
    testTag: String
) {
    val colors = AuraGlassTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.trackInactive
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
