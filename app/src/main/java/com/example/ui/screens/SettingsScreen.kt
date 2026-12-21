package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppThemeMode
import com.example.data.local.PlaybackNetworkMode
import com.example.player.RepeatModeState
import com.example.player.SoundQualityProfile
import com.example.ui.components.GlassPanel
import com.example.ui.components.LiquidSegmentItem
import com.example.ui.components.LiquidWaterSegmentedBar
import com.example.ui.components.Neu3DCircularBadge
import com.example.ui.components.Neu3DIcon
import com.example.ui.components.formatAlbumDuration
import com.example.ui.components.formatBytesMb
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.theme.*
import com.example.ui.viewmodel.MusicUiState
import com.example.widget.AuraMusicWidgetProvider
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
    onSelectNetworkMode: (PlaybackNetworkMode) -> Unit,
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
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Theme, Ultra HD Dolby Atmos, battery saver & audio sources",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                Neu3DCircularBadge(
                    icon = Icons.Filled.Settings,
                    tint = SoftSlateBlue,
                    backgroundColor = SoftSlateBlueBg,
                    borderColor = Color(0xFFC4D1E2),
                    size = 40.dp,
                    iconSize = 21.dp
                )
            }
        }

        // Quick Controls Card (Theme, Eco Battery, Add Audio)
        item(key = "settings_quick_controls_card") {
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassMedium,
                accentBorder = if (colors.isDark) SoftSlateBlue.copy(alpha = 0.45f) else Color(0xFFD5E3F6),
                elevationShadow = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Quick Controls",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_quick_theme_cycle"),
                            shape = RoundedCornerShape(18.dp),
                            tintColor = if (colors.isDark) SoftLightBlue.copy(alpha = 0.18f) else SoftLightBlueBg,
                            accentBorder = if (colors.isDark) SoftLightBlue.copy(alpha = 0.45f) else SoftLightBlueBorder,
                            elevationShadow = 4.dp,
                            onClick = {
                                val modes = AppThemeMode.entries
                                val next = modes[(modes.indexOf(settings.themeMode) + 1) % modes.size]
                                onSelectThemeMode(next)
                            }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 13.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Neu3DIcon(
                                    icon = AuraIcons.Sparkles,
                                    contentDescription = "Switch Theme",
                                    tint = SoftLightBlue,
                                    size = 21.dp
                                )
                                Text(
                                    text = settings.themeMode.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (colors.isDark) colors.textPrimary else DarkNavyTitle,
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
                            tintColor = if (colors.isDark) {
                                if (settings.ecoBatteryMode) SoftGreen.copy(alpha = 0.22f) else colors.glassSubtle
                            } else {
                                if (settings.ecoBatteryMode) SoftMintBg else Color(0xFFF3F8FF)
                            },
                            accentBorder = if (settings.ecoBatteryMode) SoftGreenBorder else Color(0xFFD0DEF4),
                            elevationShadow = 4.dp,
                            onClick = { onToggleEcoBattery(!settings.ecoBatteryMode) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 13.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Neu3DIcon(
                                    icon = AuraIcons.BatteryEco,
                                    contentDescription = "Toggle Battery Saver",
                                    tint = if (settings.ecoBatteryMode) SoftGreen else MutedDarkGrey,
                                    size = 21.dp
                                )
                                Text(
                                    text = if (settings.ecoBatteryMode) "Eco On" else "Eco Off",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (settings.ecoBatteryMode) SoftGreen else colors.textSecondary,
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
                            tintColor = if (colors.isDark) SoftLavender.copy(alpha = 0.18f) else SoftLavenderBg,
                            accentBorder = if (colors.isDark) SoftLavender.copy(alpha = 0.45f) else SoftLavenderBorder,
                            elevationShadow = 4.dp,
                            onClick = onOpenAddAudioDialog
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 13.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Neu3DIcon(
                                    icon = Icons.Filled.Add,
                                    contentDescription = "Add local audio or stream URL",
                                    tint = SoftLavender,
                                    size = 21.dp
                                )
                                Text(
                                    text = "Add Audio",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (colors.isDark) SoftLavender else DarkNavyTitle,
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
                accentBorder = if (colors.isDark) SoftLightBlue.copy(alpha = 0.45f) else Color(0xFFD5E3F6),
                elevationShadow = 6.dp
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Neu3DCircularBadge(
                                icon = AuraIcons.SoundWave,
                                tint = SoftLightBlue,
                                backgroundColor = SoftLightBlueBg,
                                borderColor = SoftLightBlueBorder,
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Column {
                                Text(
                                    text = "Ultra HD & Dolby Atmos Sound",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Hi-Res Studio • ${activeProfile.description}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        GlassPanel(
                            shape = CircleShape,
                            tintColor = if (colors.isDark) SoftGreen.copy(alpha = 0.22f) else SoftMintBg,
                            accentBorder = SoftMintBorder,
                            elevationShadow = 3.dp
                        ) {
                            Text(
                                text = if (settings.dolbyAtmosEnabled || activeProfile == SoundQualityProfile.DOLBY_ATMOS) {
                                    "ATMOS"
                                } else {
                                    activeProfile.shortBadge
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SoftGreen,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SoundQualityProfile.entries, key = { it.name }) { profile ->
                            val selected = activeProfile == profile
                            GlassPanel(
                                modifier = Modifier.testTag("settings_sound_${profile.name.lowercase()}"),
                                shape = CircleShape,
                                tintColor = if (selected) {
                                    if (colors.isDark) SoftLightBlue.copy(alpha = 0.24f) else SoftLightBlueBg
                                } else colors.glassStrong,
                                accentBorder = if (selected) SoftLightBlue else Color(0xFFD0DEF4),
                                elevationShadow = if (selected) 4.dp else 2.dp,
                                onClick = { onSelectSoundQuality(profile) }
                            ) {
                                Text(
                                    text = profile.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) SoftLightBlue else colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    SettingsSwitchRow(
                        title = "Dolby Atmos 3D Spatial Audio",
                        subtitle = "Universal 3D surround virtualizer, spatial height & deep stage on all phones",
                        checked = settings.dolbyAtmosEnabled,
                        onCheckedChange = onToggleDolbyAtmos,
                        accentColor = SoftLightBlue,
                        testTag = "settings_dolby_atmos_switch"
                    )

                    SettingsSwitchRow(
                        title = "Ultra-Smooth Audio Fade",
                        subtitle = "Silky 180ms volume ramp on Play & Pause with zero audio clicks or pops",
                        checked = settings.smoothFadeEnabled,
                        onCheckedChange = onToggleSmoothFade,
                        accentColor = SoftGreen,
                        testTag = "settings_smooth_fade_switch"
                    )

                    GlassPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_system_dolby_button"),
                        shape = CircleShape,
                        tintColor = if (colors.isDark) SoftTeal.copy(alpha = 0.18f) else Color(0xFFE3F4F4),
                        accentBorder = if (colors.isDark) SoftTeal.copy(alpha = 0.45f) else Color(0xFFB3DFE0),
                        elevationShadow = 4.dp,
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
                            Neu3DIcon(
                                icon = AuraIcons.SoundWave,
                                contentDescription = "Open Phone Dolby Atmos or Sound Effects",
                                tint = SoftTeal,
                                size = 17.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Phone Dolby Atmos / Sound Effects",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (colors.isDark) SoftTeal else DarkNavyTitle
                            )
                        }
                    }
                }
            }
        }

        // 1. Appearance & 100% Pure Water Liquid Glass Theme Card
        item(key = "settings_appearance_card") {
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassStrong,
                borderWidth = 1.2.dp,
                accentBorder = if (colors.isDark) SoftLavender.copy(alpha = 0.45f) else Color(0xFFD5E3F6),
                elevationShadow = 6.dp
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Neu3DCircularBadge(
                                icon = AuraIcons.Sparkles,
                                tint = SoftLavender,
                                backgroundColor = SoftLavenderBg,
                                borderColor = SoftLavenderBorder,
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Column {
                                Text(
                                    text = "Appearance & Theme",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "3D Soft Glass Neumorphism • Pure Dark & Light",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        GlassPanel(
                            shape = CircleShape,
                            tintColor = if (colors.isDark) SoftLavender.copy(alpha = 0.22f) else SoftLavenderBg,
                            accentBorder = SoftLavenderBorder,
                            elevationShadow = 3.dp
                        ) {
                            Text(
                                text = "Glass",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SoftLavender,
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
                        accentColor = SoftLavender,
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
                accentBorder = if (colors.isDark) SoftGreen.copy(alpha = 0.45f) else Color(0xFFD5E3F6),
                elevationShadow = 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Neu3DCircularBadge(
                            icon = AuraIcons.MusicNote,
                            tint = SoftGreen,
                            backgroundColor = SoftGreenBg,
                            borderColor = SoftGreenBorder,
                            size = 34.dp,
                            iconSize = 18.dp
                        )
                        Text(
                            text = "Playback Controls",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                    }

                    SettingsSwitchRow(
                        title = "Auto-Next Play",
                        subtitle = "Automatically play the next song in the album or queue",
                        checked = settings.autoNextEnabled,
                        onCheckedChange = onToggleAutoNext,
                        accentColor = SoftLightBlue,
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
                        val activeSpeedIdx = speeds.indexOfFirst { abs(playback.playbackSpeed - it.first) < 0.05f }.coerceAtLeast(1)
                        LiquidWaterSegmentedBar(
                            items = speeds.map { (_, label) ->
                                LiquidSegmentItem(
                                    label = label,
                                    testTag = "settings_speed_${label.replace(".", "_")}",
                                    activeColor = colors.accentPrimary
                                )
                            },
                            selectedIndex = activeSpeedIdx,
                            ecoMode = settings.ecoBatteryMode,
                            onSelectIndex = { idx -> onSelectPlaybackSpeed(speeds[idx].first) },
                            height = 48.dp,
                            outerCornerRadius = 24.dp,
                            textStyle = MaterialTheme.typography.labelLarge
                        )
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
                        val activeRepeatIdx = repeatOptions.indexOfFirst { it.first == playback.repeatMode }.coerceAtLeast(0)
                        LiquidWaterSegmentedBar(
                            items = repeatOptions.map { (mode, label) ->
                                LiquidSegmentItem(
                                    label = label,
                                    testTag = "settings_repeat_${mode.name.lowercase()}",
                                    activeColor = colors.accentEmerald
                                )
                            },
                            selectedIndex = activeRepeatIdx,
                            ecoMode = settings.ecoBatteryMode,
                            onSelectIndex = { idx -> onSelectRepeatMode(repeatOptions[idx].first) },
                            height = 48.dp,
                            outerCornerRadius = 24.dp,
                            textStyle = MaterialTheme.typography.labelMedium
                        )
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
                        val activeTimerIdx = timerOptions.indexOfFirst { (mins, _) ->
                            (mins == 0 && playback.sleepTimerRemainingMs == 0L) ||
                                (mins > 0 && playback.sleepTimerRemainingMs > 0L &&
                                    ((playback.sleepTimerRemainingMs + 59_000L) / 60_000L).toInt() in (mins - 14)..mins)
                        }.coerceAtLeast(0)
                        LiquidWaterSegmentedBar(
                            items = timerOptions.map { (mins, label) ->
                                LiquidSegmentItem(
                                    label = label,
                                    testTag = "settings_sleep_timer_$mins",
                                    activeColor = colors.accentCoral
                                )
                            },
                            selectedIndex = activeTimerIdx,
                            ecoMode = settings.ecoBatteryMode,
                            onSelectIndex = { idx -> onSelectSleepTimer(timerOptions[idx].first) },
                            height = 48.dp,
                            outerCornerRadius = 24.dp,
                            textStyle = MaterialTheme.typography.labelLarge
                        )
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

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Search & Play Mode (Online / Offline)",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = when (settings.networkMode) {
                                PlaybackNetworkMode.HYBRID ->
                                    "Online + Offline: search & play both live catalog and downloaded songs"
                                PlaybackNetworkMode.ONLINE_ONLY ->
                                    "Online Only: search & stream live online songs (auto 96kbps on weak 1-bar signal)"
                                PlaybackNetworkMode.OFFLINE_ONLY ->
                                    "Offline Only: search & play exclusively from Download List with zero mobile data"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        val networkModes = PlaybackNetworkMode.entries
                        val activeNetIdx = networkModes.indexOf(settings.networkMode).coerceAtLeast(0)
                        LiquidWaterSegmentedBar(
                            items = networkModes.map { mode ->
                                LiquidSegmentItem(
                                    label = mode.label,
                                    testTag = "settings_network_mode_${mode.name.lowercase()}",
                                    activeColor = when (mode) {
                                        PlaybackNetworkMode.HYBRID -> colors.accentPrimary
                                        PlaybackNetworkMode.ONLINE_ONLY -> colors.accentEmerald
                                        PlaybackNetworkMode.OFFLINE_ONLY -> colors.accentAmber
                                    }
                                )
                            },
                            selectedIndex = activeNetIdx,
                            ecoMode = settings.ecoBatteryMode,
                            onSelectIndex = { idx -> onSelectNetworkMode(networkModes[idx]) },
                            height = 50.dp,
                            outerCornerRadius = 25.dp,
                            textStyle = MaterialTheme.typography.labelMedium
                        )
                    }

                    SettingsSwitchRow(
                        title = "Offline-Only Mode",
                        subtitle = "Quick toggle to lock search & playback to Download List only",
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
    val modes = AppThemeMode.entries
    val selectedIndex = modes.indexOf(selectedMode).coerceAtLeast(0)

    LiquidWaterSegmentedBar(
        items = modes.map { mode ->
            LiquidSegmentItem(
                label = mode.label,
                testTag = "settings_theme_${mode.name.lowercase()}",
                activeColor = if (colors.isDark) colors.accentPrimary else Color(0xFF0F172A)
            )
        },
        selectedIndex = selectedIndex,
        ecoMode = ecoMode,
        onSelectIndex = { idx -> onSelectThemeMode(modes[idx]) },
        height = 56.dp,
        outerCornerRadius = 28.dp,
        textStyle = MaterialTheme.typography.labelLarge
    )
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
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor,
                checkedBorderColor = accentColor,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = if (colors.isDark) Color(0xFF1E222D) else Color(0xFFD5E1F2),
                uncheckedBorderColor = if (colors.isDark) Color(0xFF2D3342) else Color(0xFFBDD0EA)
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
