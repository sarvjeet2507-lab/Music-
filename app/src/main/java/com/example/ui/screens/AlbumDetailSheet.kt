package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.data.remote.MusicAlbum
import com.example.ui.components.DynamicAuraBackground
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassTrackRow
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatAlbumDuration
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.viewmodel.MusicUiState

@Composable
fun AlbumDetailOverlay(
    album: MusicAlbum,
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onDismiss: () -> Unit,
    onPlayAlbum: (MusicAlbum, Int, Boolean?) -> Unit,
    onDownloadAlbum: (MusicAlbum) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddToPlaylistClick: (TrackEntity) -> Unit
) {
    val colors = AuraGlassTheme.colors
    val tracks = album.tracks
    val totalMs = album.resolvedTotalDurationMs

    BackHandler(onBack = onDismiss)

    val isCoveredByPlayer = uiState.isFullPlayerOpen
    Box(modifier = Modifier.fillMaxSize()) {
        DynamicAuraBackground(
            artworkKey = album.localArtworkKey,
            artworkUrl = album.artworkUrl,
            dynamicBlurEnabled = uiState.settings.dynamicBlurEnabled && !isCoveredByPlayer,
            ecoMode = uiState.settings.ecoBatteryMode,
            isPlaying = uiState.playback.isPlaying && !isCoveredByPlayer
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = bottomInsetPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "album_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back from album",
                        onClick = onDismiss,
                        modifier = Modifier.testTag("album_detail_back_button")
                    )

                    GlassPanel(
                        shape = RoundedCornerShape(16.dp),
                        tintColor = colors.glassMedium,
                        accentBorder = colors.accentPrimary.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AuraIcons.AlbumDisc,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "ALBUM • ${formatTimeMs(totalMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary
                            )
                        }
                    }

                    GlassCircleIconButton(
                        icon = AuraIcons.Download,
                        contentDescription = "Download entire album offline",
                        tint = colors.accentEmerald,
                        containerColor = colors.accentEmerald.copy(alpha = 0.16f),
                        onClick = { onDownloadAlbum(album) },
                        modifier = Modifier.testTag("album_download_all_button")
                    )
                }
            }

            item(key = "album_hero_card") {
                GlassPanel(
                    shape = RoundedCornerShape(28.dp),
                    tintColor = colors.glassMedium,
                    accentBorder = colors.accentPrimary.copy(alpha = 0.65f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TrackArtwork(
                                artworkUrl = album.artworkUrl,
                                localKey = album.localArtworkKey,
                                contentDescription = "${album.title} artwork",
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(RoundedCornerShape(22.dp))
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = album.genre.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentPrimary
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = album.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = album.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${album.resolvedTrackCount} tracks • Total ${formatAlbumDuration(totalMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentEmerald
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                                    )
                                    .clickable { onPlayAlbum(album, 0, false) }
                                    .padding(vertical = 12.dp)
                                    .testTag("album_play_all_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = AuraIcons.Play,
                                        contentDescription = null,
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Play Album",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onAccent
                                    )
                                }
                            }

                            GlassPanel(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(18.dp),
                                tintColor = colors.glassStrong,
                                onClick = { onPlayAlbum(album, 0, true) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = AuraIcons.Shuffle,
                                        contentDescription = null,
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Shuffle",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isLoadingAlbumTracks && tracks.isEmpty()) {
                item(key = "album_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.accentPrimary)
                    }
                }
            } else {
                item(key = "album_tracks_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Album Tracklist",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = formatTimeMs(totalMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentPrimary
                        )
                    }
                }

                itemsIndexed(
                    items = tracks,
                    key = { idx, t -> "alb_${t.id}_$idx" },
                    contentType = { _, _ -> "track_row" }
                ) { index, track ->
                    val isActive = uiState.playback.currentTrack?.id == track.id
                    GlassTrackRow(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && uiState.playback.showPauseButton,
                        ecoMode = uiState.settings.ecoBatteryMode,
                        downloadProgress = uiState.downloadProgress[track.id],
                        activeDurationMs = uiState.playback.durationMs,
                        onPlayClick = { onPlayAlbum(album, index, null) },
                        onDownloadClick = { onDownloadTrack(track) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                        onToggleFavoriteClick = { onToggleFavorite(track) }
                    )
                }
            }
        }
    }
}
