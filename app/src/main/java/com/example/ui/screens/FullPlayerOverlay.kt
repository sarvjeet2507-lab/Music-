package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.data.remote.SpotifyApi
import com.example.player.RepeatModeState
import com.example.ui.components.DynamicAuraBackground
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassSeekBar
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.theme.auraPaletteForKey
import com.example.ui.viewmodel.MusicUiState

@Composable
fun FullPlayerOverlay(
    uiState: MusicUiState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekToFraction: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleAutoNext: () -> Unit,
    onCycleSpeed: () -> Unit,
    onCycleSoundQuality: () -> Unit,
    onOpenInSpotify: (String) -> Unit,
    onCycleSleepTimer: () -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onAddToPlaylistClick: (TrackEntity) -> Unit,
    onJumpToQueueIndex: (Int) -> Unit
) {
    val colors = AuraGlassTheme.colors
    val playback = uiState.playback
    val track = playback.currentTrack ?: return
    val palette = auraPaletteForKey(track.localArtworkKey, isDark = colors.isDark)
    var showQueueSheet by remember { mutableStateOf(false) }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    BackHandler(enabled = true) {
        if (showQueueSheet) {
            showQueueSheet = false
        } else {
            onDismiss()
        }
    }

    val artScale by animateFloatAsState(
        targetValue = if (playback.showPauseButton) 1.0f else 0.93f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artworkScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragAccumulated > 150f) onDismiss()
                        dragAccumulated = 0f
                    },
                    onDragCancel = { dragAccumulated = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) dragAccumulated += dragAmount
                    }
                )
            }
    ) {
        DynamicAuraBackground(
            artworkKey = track.localArtworkKey,
            artworkUrl = track.artworkUrl,
            dynamicBlurEnabled = uiState.settings.dynamicBlurEnabled,
            ecoMode = uiState.settings.ecoBatteryMode,
            isPlaying = playback.isPlaying
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp)
        ) {
            val isWide = maxWidth > 680.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isWide) 820.dp else 540.dp)
                    .align(Alignment.Center),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Player Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassCircleIconButton(
                        icon = AuraIcons.ChevronDown,
                        contentDescription = "Minimize player",
                        onClick = onDismiss,
                        modifier = Modifier.testTag("full_player_collapse_button")
                    )

                    GlassPanel(
                        shape = RoundedCornerShape(18.dp),
                        tintColor = colors.glassMedium,
                        accentBorder = if (playback.isOfflineSource) colors.accentEmerald else colors.accentPrimary,
                        onClick = onCycleSoundQuality,
                        modifier = Modifier.testTag("full_player_sound_quality_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (playback.isOfflineSource) AuraIcons.OfflinePin else AuraIcons.SoundWave,
                                contentDescription = "Cycle sound quality profile",
                                tint = if (playback.isOfflineSource) colors.accentEmerald else colors.accentPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (playback.isOfflineSource) {
                                    "OFFLINE • ${playback.soundQualityProfile.shortBadge}"
                                } else {
                                    playback.soundQualityProfile.shortBadge
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary
                            )
                        }
                    }

                    GlassCircleIconButton(
                        icon = AuraIcons.QueueMusic,
                        contentDescription = "Open queue",
                        tint = if (showQueueSheet) colors.accentPrimary else colors.textPrimary,
                        onClick = { showQueueSheet = !showQueueSheet },
                        modifier = Modifier.testTag("full_player_queue_button")
                    )
                }

                // Hero Album Art in Frosted Glass Frame
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassPanel(
                        modifier = Modifier
                            .widthIn(max = 310.dp)
                            .fillMaxWidth(0.84f)
                            .aspectRatio(1f)
                            .scale(artScale)
                            .shadow(
                                elevation = 24.dp,
                                shape = RoundedCornerShape(32.dp),
                                ambientColor = palette.primaryGlow,
                                spotColor = palette.secondaryGlow
                            ),
                        shape = RoundedCornerShape(32.dp),
                        tintColor = colors.glassMedium,
                        borderWidth = 1.5.dp,
                        accentBorder = colors.accentPrimary
                    ) {
                        TrackArtwork(
                            artworkUrl = track.artworkUrl,
                            localKey = track.localArtworkKey,
                            contentDescription = "${track.title} album artwork",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                                .clip(RoundedCornerShape(26.dp))
                        )
                    }
                }

                // Track Info + Controls
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${track.artist} • ${track.album}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val spotifyId = SpotifyApi.extractSpotifyTrackId(track.id)
                        if (spotifyId != null) {
                            IconButton(
                                onClick = { onOpenInSpotify(spotifyId) },
                                modifier = Modifier.testTag("full_player_open_spotify_button")
                            ) {
                                Icon(
                                    imageVector = AuraIcons.SpotifyWaves,
                                    contentDescription = "Open full song in Spotify",
                                    tint = colors.accentEmerald,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { onToggleFavorite(track) },
                            modifier = Modifier.testTag("full_player_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (track.isFavorite) colors.accentCoral else colors.textSecondary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Live Actual Album Timing Pill (tapping opens full album/queue tracklist)
                    if (playback.queue.size > 1) {
                        GlassPanel(
                            shape = RoundedCornerShape(16.dp),
                            tintColor = colors.glassSubtle,
                            accentBorder = colors.accentPrimary.copy(alpha = 0.45f),
                            onClick = { showQueueSheet = true },
                            modifier = Modifier.testTag("full_player_album_timing_bar")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = AuraIcons.AlbumDisc,
                                            contentDescription = null,
                                            tint = colors.accentPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${playback.resolvedAlbumLabel} • ${(playback.currentIndex + 1).coerceAtLeast(1)}/${playback.queue.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${formatTimeMs(playback.albumElapsedMs)} / ${formatTimeMs(playback.albumTotalDurationMs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accentPrimary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.trackInactive)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(playback.albumProgressFraction)
                                            .height(3.dp)
                                            .background(
                                                Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                                            )
                                    )
                                }
                            }
                        }
                    }

                    // Seekbar + Exact Song Timing (Elapsed / Remaining / Total)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        GlassSeekBar(
                            progress = playback.progressFraction,
                            onSeek = onSeekToFraction,
                            activeStart = colors.accentPrimary,
                            activeEnd = colors.accentCoral,
                            modifier = Modifier.testTag("full_player_seekbar")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatTimeMs(playback.positionMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            Text(
                                text = "-${formatTimeMs(playback.trackRemainingMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                            Text(
                                text = formatTimeMs(playback.durationMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                    }

                    // Primary Transport Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleShuffle,
                            modifier = Modifier.testTag("full_player_shuffle_button")
                        ) {
                            Icon(
                                imageVector = AuraIcons.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (playback.shuffleEnabled) colors.accentPrimary else colors.textMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        GlassCircleIconButton(
                            icon = AuraIcons.SkipPrevious,
                            contentDescription = "Previous track",
                            onClick = onSkipPrevious,
                            size = 54.dp,
                            iconSize = 26.dp,
                            modifier = Modifier.testTag("full_player_prev_button")
                        )

                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .shadow(
                                    elevation = 20.dp,
                                    shape = CircleShape,
                                    ambientColor = colors.accentPrimary,
                                    spotColor = colors.accentPrimary
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                                )
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("full_player_play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (playback.isBuffering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(64.dp),
                                    color = colors.onAccent.copy(alpha = 0.45f),
                                    strokeWidth = 2.5.dp
                                )
                            }
                            Icon(
                                imageVector = if (playback.showPauseButton) AuraIcons.Pause else AuraIcons.Play,
                                contentDescription = if (playback.showPauseButton) "Pause" else "Play",
                                tint = colors.onAccent,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        GlassCircleIconButton(
                            icon = AuraIcons.SkipNext,
                            contentDescription = "Next track",
                            onClick = onSkipNext,
                            size = 54.dp,
                            iconSize = 26.dp,
                            modifier = Modifier.testTag("full_player_next_button")
                        )

                        Box(contentAlignment = Alignment.Center) {
                            IconButton(
                                onClick = onCycleRepeat,
                                modifier = Modifier.testTag("full_player_repeat_button")
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Repeat,
                                    contentDescription = "Repeat mode",
                                    tint = if (playback.repeatMode != RepeatModeState.OFF) colors.accentPrimary else colors.textMuted,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (playback.repeatMode == RepeatModeState.ONE) {
                                Text(
                                    text = "1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentPrimary,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                )
                            }
                        }
                    }

                    // Bottom Frosted Utility Pill Dock
                    GlassPanel(
                        shape = RoundedCornerShape(22.dp),
                        tintColor = colors.glassSubtle
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val progress = uiState.downloadProgress[track.id]
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = !track.isOfflineAvailable && progress == null) {
                                        onDownloadTrack(track)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (progress != null) {
                                    CircularProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.size(16.dp),
                                        color = colors.accentPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (track.isOfflineAvailable) AuraIcons.OfflinePin else AuraIcons.Download,
                                        contentDescription = "Offline status",
                                        tint = if (track.isOfflineAvailable) colors.accentEmerald else colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = if (track.isOfflineAvailable) "Offline" else "Save",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (track.isOfflineAvailable) colors.accentEmerald else colors.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onCycleSpeed)
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                                    .testTag("full_player_speed_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${playback.playbackSpeed}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (playback.playbackSpeed != 1.0f) colors.accentPrimary else colors.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onToggleAutoNext)
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                                    .testTag("full_player_autonext_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = AuraIcons.SkipNext,
                                    contentDescription = "Auto-Next Play",
                                    tint = if (playback.autoNextEnabled) colors.accentPrimary else colors.textMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (playback.autoNextEnabled) "Auto" else "Manual",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (playback.autoNextEnabled) colors.accentPrimary else colors.textMuted
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onCycleSleepTimer)
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                                    .testTag("full_player_timer_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Timer,
                                    contentDescription = "Sleep timer",
                                    tint = if (playback.sleepTimerRemainingMs > 0L) colors.accentCoral else colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (playback.sleepTimerRemainingMs > 0L) {
                                        formatTimeMs(playback.sleepTimerRemainingMs)
                                    } else "Timer",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (playback.sleepTimerRemainingMs > 0L) colors.accentCoral else colors.textSecondary
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onAddToPlaylistClick(track) }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = AuraIcons.PlaylistAdd,
                                    contentDescription = "Add to playlist",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "List",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Slide-Up Up Next Queue Glass Sheet
        AnimatedVisibility(
            visible = showQueueSheet,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .navigationBarsPadding()
                    .padding(14.dp),
                shape = RoundedCornerShape(28.dp),
                tintColor = colors.elevated.copy(alpha = 0.95f),
                accentBorder = colors.accentPrimary.copy(alpha = 0.7f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playback.resolvedAlbumLabel,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${playback.queue.size} tracks • Album Time ${formatTimeMs(playback.albumTotalDurationMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentPrimary
                            )
                        }
                        IconButton(onClick = { showQueueSheet = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close queue", tint = colors.textSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(playback.queue, key = { idx, t -> "${t.id}_$idx" }) { index, qTrack ->
                            val isCurrent = index == playback.currentIndex
                            val displayDurMs = if (isCurrent && playback.durationMs > 1_000L) {
                                playback.durationMs
                            } else qTrack.durationMs
                            GlassPanel(
                                shape = RoundedCornerShape(16.dp),
                                tintColor = if (isCurrent) colors.accentPrimary.copy(alpha = 0.18f) else colors.glassSubtle,
                                accentBorder = if (isCurrent) colors.accentPrimary else null,
                                onClick = {
                                    onJumpToQueueIndex(index)
                                    showQueueSheet = false
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TrackArtwork(
                                        artworkUrl = qTrack.artworkUrl,
                                        localKey = qTrack.localArtworkKey,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = qTrack.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isCurrent) colors.accentPrimary else colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = qTrack.artist,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = formatTimeMs(displayDurMs),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isCurrent) colors.accentPrimary else colors.textSecondary
                                    )
                                    if (qTrack.isOfflineAvailable) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = AuraIcons.OfflinePin,
                                            contentDescription = "Offline",
                                            tint = colors.accentEmerald,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
