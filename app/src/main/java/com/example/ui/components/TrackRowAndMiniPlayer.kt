package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.player.PlaybackState
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.theme.ObsidianDeep

@Composable
fun GlassTrackRow(
    track: TrackEntity,
    isActive: Boolean,
    isPlaying: Boolean,
    ecoMode: Boolean,
    downloadProgress: Float?,
    onPlayClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    onRemoveClick: (() -> Unit)? = null,
    activePositionMs: Long = 0L,
    activeDurationMs: Long = 0L
) {
    val colors = AuraGlassTheme.colors
    val effectiveDurationMs = if (isActive && activeDurationMs > 1_000L) activeDurationMs else track.durationMs
    val rowProgress = if (isActive && effectiveDurationMs > 0L) {
        (activePositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("track_row_${track.id}"),
        shape = RoundedCornerShape(24.dp),
        tintColor = if (isActive) colors.glassStrong else colors.glassMedium,
        borderWidth = if (isActive) 1.25.dp else 1.dp,
        accentBorder = if (isActive) colors.accentPrimary else null,
        elevationShadow = if (isActive) 12.dp else 4.dp,
        onClick = onPlayClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            width = 0.85.dp,
                            color = if (colors.isDark) colors.accentPrimary.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(16.dp)
                        )
                ) {
                    TrackArtwork(
                        artworkUrl = track.artworkUrl,
                        localKey = track.localArtworkKey,
                        contentDescription = "${track.title} cover art",
                        modifier = Modifier.matchParentSize()
                    )
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(ObsidianDeep.copy(alpha = 0.56f)),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedWaveformBars(
                                isPlaying = isPlaying,
                                ecoMode = ecoMode,
                                barColor = if (colors.isDark) colors.accentPrimary else Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isActive) colors.accentPrimary else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (track.isOfflineAvailable) {
                            Icon(
                                imageVector = AuraIcons.OfflinePin,
                                contentDescription = "Saved offline",
                                tint = colors.accentEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = if (isActive) {
                                "• ${formatTimeMs(activePositionMs)} / ${formatTimeMs(effectiveDurationMs)}"
                            } else {
                                "• ${formatTimeMs(effectiveDurationMs)}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isActive) colors.accentPrimary else colors.textMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

            // Direct Play / Pause Liquid Water Droplet on Every Track Row
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActive && isPlaying) {
                            Brush.linearGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                        } else {
                            Brush.linearGradient(listOf(colors.glassStrong, colors.glassMedium))
                        }
                    )
                    .border(
                        width = 0.9.dp,
                        color = if (isActive && isPlaying) {
                            if (colors.isDark) colors.accentPrimary.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.65f)
                        } else {
                            colors.glassBorderTop.copy(alpha = 0.65f)
                        },
                        shape = CircleShape
                    )
                    .clickable(onClick = onPlayClick)
                    .testTag("row_play_pause_${track.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isActive && isPlaying) AuraIcons.Pause else AuraIcons.Play,
                    contentDescription = if (isActive && isPlaying) "Pause ${track.title}" else "Play ${track.title}",
                    tint = if (isActive && isPlaying) colors.onAccent else colors.textPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }

            if (downloadProgress != null) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { downloadProgress },
                        modifier = Modifier.size(20.dp),
                        color = colors.accentPrimary,
                        trackColor = colors.trackInactive,
                        strokeWidth = 2.5.dp
                    )
                }
            } else if (!track.isOfflineAvailable && track.streamUrl.startsWith("https://")) {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier.size(40.dp).testTag("download_btn_${track.id}")
                ) {
                    Icon(
                        imageVector = AuraIcons.Download,
                        contentDescription = "Save offline",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            IconButton(
                onClick = onToggleFavoriteClick,
                modifier = Modifier.size(40.dp).testTag("fav_btn_${track.id}")
            ) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (track.isFavorite) "Remove favorite" else "Favorite track",
                    tint = if (track.isFavorite) colors.accentCoral else colors.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            if (onRemoveClick != null) {
                IconButton(
                    onClick = onRemoveClick,
                    modifier = Modifier.size(40.dp).testTag("remove_btn_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove track",
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onAddToPlaylistClick,
                    modifier = Modifier.size(40.dp).testTag("playlist_add_btn_${track.id}")
                ) {
                    Icon(
                        imageVector = AuraIcons.PlaylistAdd,
                        contentDescription = "Add to playlist",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                }
            }

            if (isActive) {
                HomeMusicBeatGraph(
                    isPlaying = isPlaying,
                    trackSeed = track.id.hashCode(),
                    playbackSpeed = 1.0f,
                    ecoMode = ecoMode,
                    height = 18.dp,
                    barCount = 30,
                    testTag = "track_row_beat_graph_${track.id}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(colors.trackInactive)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(rowProgress)
                            .height(2.5.dp)
                            .background(
                                Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun FloatingGlassMiniPlayer(
    playback: PlaybackState,
    ecoMode: Boolean,
    onOpenFullPlayer: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playback.currentTrack ?: return
    val colors = AuraGlassTheme.colors

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mini_player_bar"),
        shape = RoundedCornerShape(28.dp),
        tintColor = colors.glassStrong,
        borderWidth = 1.25.dp,
        accentBorder = colors.accentPrimary.copy(alpha = 0.75f),
        elevationShadow = if (colors.isDark) 20.dp else 14.dp,
        onClick = onOpenFullPlayer
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(colors.trackInactive)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(playback.progressFraction)
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentCoral))
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(
                    artworkUrl = track.artworkUrl,
                    localKey = track.localArtworkKey,
                    contentDescription = "${track.title} artwork",
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (playback.isOfflineSource) {
                            Icon(
                                imageVector = AuraIcons.OfflinePin,
                                contentDescription = "Playing offline",
                                tint = colors.accentEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "• ${formatTimeMs(playback.positionMs)} / ${formatTimeMs(playback.durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentPrimary,
                            maxLines = 1,
                            softWrap = false
                        )
                        if (playback.isPlaying) {
                            AnimatedWaveformBars(
                                isPlaying = true,
                                ecoMode = ecoMode,
                                barColor = colors.accentPrimary
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.size(38.dp).testTag("mini_skip_prev_button")
                ) {
                    Icon(
                        imageVector = AuraIcons.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = colors.accentPrimary.copy(alpha = 0.45f)
                        )
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(colors.accentPrimary, colors.accentEmerald)))
                        .border(
                            width = 1.dp,
                            color = if (colors.isDark) colors.accentPrimary.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.65f),
                            shape = CircleShape
                        )
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("mini_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = colors.onAccent.copy(alpha = 0.45f),
                            strokeWidth = 2.dp
                        )
                    }
                    Icon(
                        imageVector = if (playback.showPauseButton) AuraIcons.Pause else AuraIcons.Play,
                        contentDescription = if (playback.showPauseButton) "Pause" else "Play",
                        tint = colors.onAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(38.dp).testTag("mini_skip_next_button")
                ) {
                    Icon(
                        imageVector = AuraIcons.SkipNext,
                        contentDescription = "Next track",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            HomeMusicBeatGraph(
                isPlaying = playback.isPlaying,
                trackSeed = track.id.hashCode(),
                playbackSpeed = playback.playbackSpeed,
                ecoMode = ecoMode,
                height = 22.dp,
                barCount = 28,
                testTag = "mini_player_beat_graph",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
            )
        }
    }
}
