package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.PowerManager
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.R
import com.example.data.local.AppThemeMode
import com.example.player.RepeatModeState
import com.example.player.SoundQualityProfile
import com.example.ui.components.GlassPanel
import com.example.ui.components.PureWaterLiquidDroplet
import com.example.ui.components.drawDock3DSurfaceTexture
import com.example.ui.components.formatAlbumDuration
import com.example.ui.components.formatBytesMb
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.viewmodel.MusicUiState
import com.example.widget.AuraMusicWidgetProvider
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun SettingsScreen(
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDynamicBlur: (Boolean) -> Unit,
    onSelectSoundQuality: (SoundQualityProfile) -> Unit,
    onToggleDolbyAtmos: (Boolean) -> Unit,
    onToggleSmoothFade: (Boolean) -> Unit,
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
                        text = "Theme, Ultra HD Dolby Atmos, battery saver & audio sources",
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

        // Quick Controls Card (Theme, Charging/Eco Battery, Plus/Add Audio)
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

        // 0. Ultra HD & Dolby Atmos Sound Quality Card
        item(key = "settings_sound_quality_card") {
            val activeProfile = settings.soundQualityProfile
            val context = LocalContext.current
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
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = AuraIcons.SoundWave,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                            Column {
                                Text(
                                    text = "Ultra HD & Dolby Atmos Sound",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "32-bit Hi-Res • ${activeProfile.description}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        GlassPanel(
                            shape = CircleShape,
                            tintColor = colors.accentEmerald.copy(alpha = 0.18f),
                            accentBorder = colors.accentEmerald.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = if (settings.dolbyAtmosEnabled || activeProfile == SoundQualityProfile.DOLBY_ATMOS) {
                                    "ATMOS"
                                } else {
                                    activeProfile.shortBadge
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentEmerald,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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
                        title = "Dolby Atmos 3D Spatial Audio",
                        subtitle = "Universal 3D surround virtualizer, spatial height & deep stage on all phones",
                        checked = settings.dolbyAtmosEnabled,
                        onCheckedChange = onToggleDolbyAtmos,
                        accentColor = colors.accentPrimary,
                        testTag = "settings_dolby_atmos_switch"
                    )

                    SettingsSwitchRow(
                        title = "Ultra-Smooth Audio Fade",
                        subtitle = "Silky 180ms volume ramp on Play & Pause with zero audio clicks or pops",
                        checked = settings.smoothFadeEnabled,
                        onCheckedChange = onToggleSmoothFade,
                        accentColor = colors.accentEmerald,
                        testTag = "settings_smooth_fade_switch"
                    )

                    GlassPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_system_dolby_button"),
                        shape = RoundedCornerShape(16.dp),
                        tintColor = colors.accentPrimary.copy(alpha = 0.14f),
                        accentBorder = colors.accentPrimary.copy(alpha = 0.52f),
                        onClick = {
                            val effectIntent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                                if (playback.audioSessionId > 0) {
                                    putExtra(AudioEffect.EXTRA_AUDIO_SESSION, playback.audioSessionId)
                                }
                            }
                            val resolved = effectIntent.resolveActivity(context.packageManager)
                            if (resolved != null) {
                                runCatching { context.startActivity(effectIntent) }
                            } else {
                                Toast.makeText(
                                    context,
                                    "Built-in AuraPlay Dolby Atmos 3D & Ultra HD DSP active for all phones",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 11.dp, horizontal = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AuraIcons.SoundWave,
                                contentDescription = "Open Phone Dolby Atmos or Sound Effects",
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Phone Dolby Atmos / Sound Effects",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentPrimary
                            )
                        }
                    }
                }
            }
        }

        // 1. Appearance & 100% Pure Water Liquid Glass Theme Card
        item(key = "settings_appearance_card") {
            GlassPanel(
                shape = RoundedCornerShape(28.dp),
                tintColor = colors.glassStrong,
                borderWidth = 1.25.dp,
                accentBorder = colors.accentPrimary.copy(alpha = 0.68f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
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
                                    text = "100% Pure Water Liquid Glass • Pure Dark & Light",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        GlassPanel(
                            shape = CircleShape,
                            tintColor = colors.accentPrimary.copy(alpha = 0.18f),
                            accentBorder = colors.accentPrimary.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = "Liquid",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LiquidWaterThemeSwitcher(
                        selectedMode = settings.themeMode,
                        ecoMode = settings.ecoBatteryMode,
                        onSelectThemeMode = onSelectThemeMode
                    )

                    SettingsSwitchRow(
                        title = "100% Pure Water Liquid Glass",
                        subtitle = "Crystal water meniscus, specular refraction & liquid droplet dock across entire app",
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

        // 5. Home & Lock Screen Water Liquid Glass Widget (4x2 - 5x2)
        item(key = "settings_home_widget_card") {
            val context = LocalContext.current
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val providerComponent = ComponentName(context, AuraMusicWidgetProvider::class.java)
            val activeWidgetCount = runCatching {
                appWidgetManager.getAppWidgetIds(providerComponent).size
            }.getOrDefault(0)

            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassSubtle,
                accentBorder = colors.accentPrimary.copy(alpha = 0.62f),
                waterTextureIntensity = 0.24f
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
                                text = "Home & Lock Screen Widget",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Water Liquid Glass player (4×2 to 5×2) • Works on any phone" +
                                    if (activeWidgetCount > 0) " • $activeWidgetCount active" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        Icon(
                            imageVector = AuraIcons.Sparkles,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    GlassPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_add_home_widget_button"),
                        shape = RoundedCornerShape(16.dp),
                        tintColor = colors.accentPrimary.copy(alpha = 0.18f),
                        accentBorder = colors.accentPrimary.copy(alpha = 0.7f),
                        onClick = {
                            val pinned = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                appWidgetManager.isRequestPinAppWidgetSupported
                            ) {
                                appWidgetManager.requestPinAppWidget(providerComponent, null, null)
                            } else {
                                false
                            }
                            if (!pinned) {
                                Toast.makeText(
                                    context,
                                    "Long-press Home or Lock Screen → Widgets → AuraPlay (4×2 to 5×2)",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add AuraPlay Widget to Home Screen",
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Add Liquid Glass Widget (4×2 – 5×2)",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.accentPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidWaterThemeSwitcher(
    selectedMode: AppThemeMode,
    ecoMode: Boolean,
    onSelectThemeMode: (AppThemeMode) -> Unit
) {
    val colors = AuraGlassTheme.colors
    val liquidGlass = AuraGlassTheme.liquidGlassEnabled
    val context = LocalContext.current
    val modes = AppThemeMode.entries
    val selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0)
    val dropletIndex = remember { Animatable(selectedIndex.toFloat()) }
    val dropletSquish = remember { Animatable(0f) }
    val density = LocalDensity.current

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val isSystemPowerSaver = remember(lifecycleState) {
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
    }
    val isLowPowerMode = ecoMode || isSystemPowerSaver

    // Bouncy, flexible ultra-smooth water droplet glide with 0% idle CPU/GPU drain
    LaunchedEffect(selectedIndex, isResumed, isLowPowerMode) {
        if (!isResumed) {
            dropletIndex.snapTo(selectedIndex.toFloat())
            dropletSquish.snapTo(0f)
        } else if (isLowPowerMode) {
            dropletSquish.snapTo(0f)
            dropletIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = tween(durationMillis = 140)
            )
        } else {
            launch {
                dropletSquish.snapTo(1f)
                dropletSquish.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.42f, stiffness = 340f)
                )
            }
            dropletIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(dampingRatio = 0.54f, stiffness = 215f)
            )
        }
    }

    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(
                if (liquidGlass && !isLowPowerMode) {
                    Modifier.shadow(
                        elevation = if (colors.isDark) 10.dp else 10.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = if (colors.isDark) Color.Black.copy(alpha = 0.90f) else Color(0xFF0F172A).copy(alpha = 0.14f),
                        spotColor = if (colors.isDark) Color.Black.copy(alpha = 0.84f) else Color(0xFF0F172A).copy(alpha = 0.10f)
                    )
                } else Modifier
            ),
        shape = RoundedCornerShape(26.dp),
        tintColor = if (colors.isDark) Color(0xFF000000) else Color(0xFFF6F9FC),
        borderWidth = 1.35.dp,
        accentBorder = if (colors.isDark) Color(0xFF222224) else Color.White,
        waterTextureIntensity = 0.0f
    ) {
        // Pure-plane 3D Black (Dark Mode) / Pure-plane 3D White (Light Mode)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(26.dp))
                .drawBehind {
                    drawDock3DSurfaceTexture(
                        isDark = colors.isDark,
                        cornerRadiusPx = 26.dp.toPx()
                    )
                }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val slotWidth = maxWidth / modes.size
            val slotWidthPx = with(density) { slotWidth.toPx() }

            PureWaterLiquidDroplet(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val pos = dropletIndex.value
                        val vel = (dropletIndex.velocity / 10f).coerceIn(-1.4f, 1.4f)
                        val signedDelta = (selectedIndex.toFloat() - pos).coerceIn(-1.5f, 1.5f)
                        val motionEnergy = maxOf(abs(signedDelta) * 0.72f, abs(vel) * 0.85f).coerceIn(0f, 1.25f)
                        val stretch = if (isLowPowerMode) 0f else motionEnergy
                        val squish = if (isLowPowerMode) 0f else dropletSquish.value
                        translationX = pos * slotWidthPx
                        translationY = -stretch * 1.8f + squish * 0.9f
                        scaleX = 1f + stretch * 0.20f - squish * 0.07f
                        scaleY = 1f - stretch * 0.10f + squish * 0.09f
                        rotationZ = if (isLowPowerMode) 0f else signedDelta * 2.0f + vel * 1.1f
                        cameraDistance = 12f * density.density
                    },
                shape = RoundedCornerShape(22.dp),
                motionPhaseProvider = { dropletIndex.value * 1.35f },
                animateAmbientRipple = false,
                textureIntensity = 4.0f,
                bubble3D = true,
                ecoMode = isLowPowerMode
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                modes.forEachIndexed { idx, mode ->
                    val isHighlighted by remember(idx) {
                        derivedStateOf { abs(dropletIndex.value - idx.toFloat()) < 0.45f }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { onSelectThemeMode(mode) }
                            .testTag("settings_theme_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                isHighlighted && colors.isDark -> colors.accentPrimary
                                isHighlighted -> Color(0xFF0F172A)
                                colors.isDark -> colors.textSecondary
                                else -> Color(0xFF475569)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                checkedThumbColor = if (colors.isDark) Color(0xFF041C29) else Color(0xFF004963),
                checkedTrackColor = accentColor.copy(alpha = if (colors.isDark) 0.88f else 0.78f),
                checkedBorderColor = accentColor,
                uncheckedThumbColor = if (colors.isDark) Color(0xFF2C607A) else Color(0xFF457891),
                uncheckedTrackColor = colors.trackInactive,
                uncheckedBorderColor = if (colors.isDark) Color(0xFF1F4B61) else Color(0xFF7DA8BF)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
