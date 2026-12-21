package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.player.PlaybackState
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.*

@Composable
private fun LivePositionTimeText(
    durationMs: Long,
    color: Color
) {
    val posMs = LocalPlaybackPositionMsState.current.value
    Text(
        text = "• ${formatTimeMs(posMs)} / ${formatTimeMs(durationMs)}",
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        softWrap = false
    )
}

@Composable
private fun LiveCanvasProgressBar(
    durationMs: Long,
    startColor: Color,
    endColor: Color,
    inactiveColor: Color,
    height: Dp = 2.5.dp,
    modifier: Modifier = Modifier
) {
    val posState = LocalPlaybackPositionMsState.current
    val activeBrush = remember(startColor, endColor) {
        Brush.horizontalGradient(listOf(startColor, endColor))
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        drawRect(color = inactiveColor, size = size)
        val fraction = if (durationMs > 0L) {
            (posState.value.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
        if (fraction > 0f) {
            drawRect(
                brush = activeBrush,
                size = Size(width = size.width * fraction, height = size.height)
            )
        }
    }
}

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
    val playActiveBrush = remember {
        Brush.verticalGradient(listOf(SoftPurplePlayStart, SoftPurplePlayEnd))
    }
    val playIdleBrush = remember(colors.isDark) {
        if (colors.isDark) {
            Brush.verticalGradient(listOf(Color(0xFF1A1A22), Color(0xFF0E0E14)))
        } else {
            Brush.linearGradient(listOf(Color.White, Color(0xFFEFF4FC)))
        }
    }

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("track_row_${track.id}"),
        shape = RoundedCornerShape(22.dp),
        tintColor = if (isActive) {
            if (colors.isDark) SoftLavender.copy(alpha = 0.16f) else Color(0xFFF3EEFF)
        } else {
            colors.glassMedium
        },
        borderWidth = if (isActive) 1.25.dp else 1.dp,
        accentBorder = if (isActive) SoftPurplePlayRing else null,
        elevationShadow = if (isActive) 7.dp else 4.dp,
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
                            color = if (colors.isDark) SoftLavender.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.72f),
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
                                barColor = if (colors.isDark) SoftLavender else Color.White
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (isActive) SoftPurplePlayEnd else colors.textPrimary,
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
                                tint = SoftGreen,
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
                        if (isActive) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LivePositionTimeText(
                                    durationMs = effectiveDurationMs,
                                    color = SoftLavender
                                )
                                if (isPlaying) {
                                    AnimatedWaveformBars(
                                        isPlaying = true,
                                        ecoMode = ecoMode,
                                        barColor = SoftLavender
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "• ${formatTimeMs(effectiveDurationMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

            // Direct Play / Pause 3D Soft Purple Circular Button on Every Track Row
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .then(
                        if (!colors.isDark) {
                            Modifier.shadow(
                                elevation = if (isActive && isPlaying) 6.dp else 4.dp,
                                shape = CircleShape,
                                ambientColor = if (isActive && isPlaying) SoftPurplePlayEnd.copy(alpha = 0.42f) else NeuShadowCool.copy(alpha = 0.55f),
                                spotColor = if (isActive && isPlaying) SoftPurplePlayEnd.copy(alpha = 0.36f) else NeuShadowCool.copy(alpha = 0.45f)
                            )
                        } else Modifier
                    )
                    .clip(CircleShape)
                    .background(if (isActive && isPlaying) playActiveBrush else playIdleBrush)
                    .border(
                        width = if (isActive && isPlaying) 1.5.dp else 1.dp,
                        color = if (isActive && isPlaying) {
                            if (colors.isDark) SoftLavender.copy(alpha = 0.65f) else SoftPurplePlayRing
                        } else {
                            if (colors.isDark) Color(0xFF282834) else Color.White
                        },
                        shape = CircleShape
                    )
                    .clickable(onClick = onPlayClick)
                    .testTag("row_play_pause_${track.id}"),
                contentAlignment = Alignment.Center
            ) {
                Neu3DIcon(
                    icon = if (isActive && isPlaying) AuraIcons.Pause else AuraIcons.Play,
                    contentDescription = if (isActive && isPlaying) "Pause ${track.title}" else "Play ${track.title}",
                    tint = if (isActive && isPlaying) Color.White else if (colors.isDark) Color(0xFFEAF4FA) else DarkNavyTitle,
                    size = 18.dp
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
                        color = SoftGreen,
                        trackColor = colors.trackInactive,
                        strokeWidth = 2.5.dp
                    )
                }
            } else if (!track.isOfflineAvailable && track.streamUrl.startsWith("https://")) {
                IconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier.size(40.dp).testTag("download_btn_${track.id}")
                ) {
                    Neu3DIcon(
                        icon = AuraIcons.Download,
                        contentDescription = "Save offline",
                        tint = SoftGreen,
                        size = 19.dp
                    )
                }
            }

            IconButton(
                onClick = onToggleFavoriteClick,
                modifier = Modifier.size(40.dp).testTag("fav_btn_${track.id}")
            ) {
                Neu3DIcon(
                    icon = if (track.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = if (track.isFavorite) "Remove favorite" else "Favorite track",
                    tint = if (track.isFavorite) SoftRosePink else SoftRosePink.copy(alpha = 0.72f),
                    size = 19.dp
                )
            }

            if (onRemoveClick != null) {
                IconButton(
                    onClick = onRemoveClick,
                    modifier = Modifier.size(40.dp).testTag("remove_btn_${track.id}")
                ) {
                    Neu3DIcon(
                        icon = Icons.Filled.Close,
                        contentDescription = "Remove track",
                        tint = MutedDarkGrey,
                        size = 18.dp
                    )
                }
            } else {
                IconButton(
                    onClick = onAddToPlaylistClick,
                    modifier = Modifier.size(40.dp).testTag("playlist_add_btn_${track.id}")
                ) {
                    Neu3DIcon(
                        icon = AuraIcons.PlaylistAdd,
                        contentDescription = "Add to playlist",
                        tint = SoftIndigo,
                        size = 19.dp
                    )
                }
            }
            }

            if (isActive) {
                LiveCanvasProgressBar(
                    durationMs = effectiveDurationMs,
                    startColor = SoftLavender,
                    endColor = SoftTeal,
                    inactiveColor = colors.trackInactive
                )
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
    val playBtnBrush = remember {
        Brush.verticalGradient(listOf(SoftPurplePlayStart, SoftPurplePlayEnd))
    }

    val isDark = colors.isDark
    val containerBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF000000)))
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.94f),
                    Color(0xFFF3F8FF).copy(alpha = 0.92f),
                    Color(0xFFE9F1FD).copy(alpha = 0.90f)
                )
            )
        }
    }
    val containerBorderBrush = remember(isDark) {
        if (isDark) {
            Brush.linearGradient(listOf(Color(0xFF1A1A1E), Color(0xFF101014)))
        } else {
            Brush.linearGradient(listOf(Color.White, Color(0xFFCBD9F0)))
        }
    }
    val titleColor = if (isDark) Color(0xFFF8FAFC) else DarkNavyTitle
    val subtitleColor = if (isDark) Color(0xFF94A3B8) else MutedDarkGrey

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isDark) 18.dp else 10.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = if (isDark) Color.Black else NeuShadowCool.copy(alpha = 0.55f),
                spotColor = if (isDark) Color.Black else NeuShadowCool.copy(alpha = 0.48f)
            )
            .clip(RoundedCornerShape(28.dp))
            .background(containerBrush)
            .border(
                width = 1.2.dp,
                brush = containerBorderBrush,
                shape = RoundedCornerShape(28.dp)
            )
            .clickable(onClick = onOpenFullPlayer)
            .testTag("mini_player_bar")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LiveCanvasProgressBar(
                durationMs = playback.durationMs,
                startColor = SoftLavender,
                endColor = SoftRosePink,
                inactiveColor = if (isDark) Color(0xFF161616) else Color(0xFFE2E8F0)
            )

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
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (playback.isOfflineSource) {
                            Icon(
                                imageVector = AuraIcons.OfflinePin,
                                contentDescription = "Playing offline",
                                tint = SoftGreen,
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
                            color = subtitleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        LivePositionTimeText(
                            durationMs = playback.durationMs,
                            color = SoftLavender
                        )
                        if (playback.isPlaying) {
                            AnimatedWaveformBars(
                                isPlaying = true,
                                ecoMode = ecoMode,
                                barColor = SoftLavender
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.size(38.dp).testTag("mini_skip_prev_button")
                ) {
                    Neu3DIcon(
                        icon = AuraIcons.SkipPrevious,
                        contentDescription = "Previous track",
                        tint = if (isDark) Color(0xFFCBD5E1) else MutedDarkGrey,
                        size = 21.dp
                    )
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = SoftPurplePlayEnd.copy(alpha = 0.45f),
                            spotColor = SoftPurplePlayEnd.copy(alpha = 0.42f)
                        )
                        .clip(CircleShape)
                        .background(playBtnBrush)
                        .border(
                            width = 2.dp,
                            color = if (isDark) SoftLavender.copy(alpha = 0.55f) else SoftPurplePlayRing,
                            shape = CircleShape
                        )
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("mini_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = Color.White.copy(alpha = 0.45f),
                            strokeWidth = 2.dp
                        )
                    }
                    Neu3DIcon(
                        icon = if (playback.showPauseButton) AuraIcons.Pause else AuraIcons.Play,
                        contentDescription = if (playback.showPauseButton) "Pause" else "Play",
                        tint = Color.White,
                        size = 21.dp
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(38.dp).testTag("mini_skip_next_button")
                ) {
                    Neu3DIcon(
                        icon = AuraIcons.SkipNext,
                        contentDescription = "Next track",
                        tint = if (isDark) Color(0xFFCBD5E1) else MutedDarkGrey,
                        size = 21.dp
                    )
                }
            }
        }
    }
}

