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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.TrackEntity
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassTrackRow
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatAlbumDuration
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.theme.auraPaletteForKey
import com.example.ui.viewmodel.MusicUiState

@Composable
fun PlaylistsScreen(
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onCreatePlaylistClick: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onClosePlaylist: () -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?) -> Unit,
    onDownloadPlaylistOffline: (PlaylistWithTracks) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onRemoveTrackFromPlaylist: (Long, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePlaylist = uiState.selectedPlaylist
    if (activePlaylist != null) {
        BackHandler(onBack = onClosePlaylist)
        PlaylistDetailContent(
            playlistWithTracks = activePlaylist,
            uiState = uiState,
            bottomInsetPadding = bottomInsetPadding,
            onBack = onClosePlaylist,
            onDeletePlaylist = { onDeletePlaylist(activePlaylist.playlist.id) },
            onPlayAll = { onPlayTracks(activePlaylist.tracks, 0, false) },
            onShuffle = { onPlayTracks(activePlaylist.tracks, 0, true) },
            onDownloadAll = { onDownloadPlaylistOffline(activePlaylist) },
            onPlayTrackAt = { idx -> onPlayTracks(activePlaylist.tracks, idx, null) },
            onDownloadTrack = onDownloadTrack,
            onToggleFavorite = onToggleFavorite,
            onRemoveTrack = { trackId -> onRemoveTrackFromPlaylist(activePlaylist.playlist.id, trackId) },
            modifier = modifier
        )
    } else {
        PlaylistsListContent(
            playlists = uiState.playlists,
            favoriteTracks = uiState.allLibraryTracks.filter { it.isFavorite },
            bottomInsetPadding = bottomInsetPadding,
            onCreatePlaylistClick = onCreatePlaylistClick,
            onOpenPlaylist = onOpenPlaylist,
            onPlayTracks = onPlayTracks,
            modifier = modifier
        )
    }
}

@Composable
private fun PlaylistsListContent(
    playlists: List<PlaylistWithTracks>,
    favoriteTracks: List<TrackEntity>,
    bottomInsetPadding: Dp,
    onCreatePlaylistClick: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors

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
        item(key = "playlists_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.nav_playlists),
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Mix online streams & offline downloads seamlessly",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald)))
                        .clickable(onClick = onCreatePlaylistClick)
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                        .testTag("create_playlist_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onAccent
                        )
                    }
                }
            }
        }

        if (favoriteTracks.isNotEmpty()) {
            item(key = "favorites_banner") {
                GlassPanel(
                    shape = RoundedCornerShape(24.dp),
                    tintColor = colors.accentCoral.copy(alpha = 0.14f),
                    accentBorder = colors.accentCoral.copy(alpha = 0.65f),
                    onClick = { onPlayTracks(favoriteTracks, 0, false) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.linearGradient(listOf(colors.accentCoral, colors.accentPrimary))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AuraIcons.Sparkles,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Loved Tracks",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${favoriteTracks.size} favorited track(s) • Tap to play",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        Icon(
                            imageVector = AuraIcons.Play,
                            contentDescription = "Play favorites",
                            tint = colors.accentCoral,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }

        if (playlists.isEmpty()) {
            item(key = "empty_playlists") {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    tintColor = colors.glassSubtle
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AuraIcons.QueueMusic,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = stringResource(R.string.empty_playlists_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.empty_playlists_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        } else {
            items(playlists, key = { it.playlist.id }) { item ->
                val palette = auraPaletteForKey(item.playlist.accentKey, isDark = colors.isDark)
                val offlineCount = item.tracks.count { it.isOfflineAvailable }
                val coverTrack = item.tracks.firstOrNull()

                GlassPanel(
                    shape = RoundedCornerShape(24.dp),
                    tintColor = colors.glassMedium,
                    accentBorder = colors.accentPrimary.copy(alpha = 0.45f),
                    onClick = { onOpenPlaylist(item.playlist.id) },
                    modifier = Modifier.testTag("playlist_card_${item.playlist.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(RoundedCornerShape(18.dp))
                        ) {
                            TrackArtwork(
                                artworkUrl = coverTrack?.artworkUrl.orEmpty(),
                                localKey = coverTrack?.localArtworkKey ?: item.playlist.accentKey,
                                contentDescription = "${item.playlist.name} cover",
                                modifier = Modifier.matchParentSize()
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.playlist.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.playlist.description.isNotBlank()) {
                                Text(
                                    text = item.playlist.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            val totalPlaylistMs = item.tracks.sumOf { it.durationMs }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${item.tracks.size} tracks • ${formatAlbumDuration(totalPlaylistMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentPrimary
                                )
                                if (offlineCount > 0) {
                                    Text(
                                        text = "• $offlineCount offline",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accentEmerald
                                    )
                                }
                            }
                        }

                        if (item.tracks.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(palette.primaryGlow, palette.secondaryGlow)
                                        )
                                    )
                                    .clickable { onPlayTracks(item.tracks, 0, false) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Play,
                                    contentDescription = "Play ${item.playlist.name}",
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(20.dp)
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
private fun PlaylistDetailContent(
    playlistWithTracks: PlaylistWithTracks,
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onBack: () -> Unit,
    onDeletePlaylist: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onDownloadAll: () -> Unit,
    onPlayTrackAt: (Int) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onRemoveTrack: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val coverTrack = playlistWithTracks.tracks.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomInsetPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "detail_top") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCircleIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to playlists",
                    onClick = onBack,
                    modifier = Modifier.testTag("playlist_back_button")
                )
                IconButton(
                    onClick = onDeletePlaylist,
                    modifier = Modifier.testTag("delete_playlist_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete playlist",
                        tint = colors.accentCoral
                    )
                }
            }
        }

        item(key = "detail_hero") {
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
                            artworkUrl = coverTrack?.artworkUrl.orEmpty(),
                            localKey = coverTrack?.localArtworkKey ?: playlistWithTracks.playlist.accentKey,
                            contentDescription = "${playlistWithTracks.playlist.name} artwork",
                            modifier = Modifier
                                .size(86.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlistWithTracks.playlist.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary
                            )
                            if (playlistWithTracks.playlist.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = playlistWithTracks.playlist.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val detailTotalMs = playlistWithTracks.tracks.sumOf { it.durationMs }
                            Text(
                                text = "${playlistWithTracks.tracks.size} tracks • ${formatAlbumDuration(detailTotalMs)} • ${playlistWithTracks.tracks.count { it.isOfflineAvailable }} offline",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentPrimary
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
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                                )
                                .clickable(enabled = playlistWithTracks.tracks.isNotEmpty(), onClick = onPlayAll)
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(AuraIcons.Play, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(18.dp))
                                Text("Play", style = MaterialTheme.typography.labelLarge, color = colors.onAccent)
                            }
                        }

                        GlassPanel(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            tintColor = colors.glassStrong,
                            onClick = if (playlistWithTracks.tracks.isNotEmpty()) onShuffle else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(AuraIcons.Shuffle, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                            }
                        }

                        GlassCircleIconButton(
                            icon = AuraIcons.Download,
                            contentDescription = "Download all tracks offline",
                            tint = colors.accentEmerald,
                            containerColor = colors.accentEmerald.copy(alpha = 0.16f),
                            onClick = onDownloadAll,
                            size = 44.dp
                        )
                    }
                }
            }
        }

        if (playlistWithTracks.tracks.isEmpty()) {
            item(key = "detail_empty") {
                GlassPanel(shape = RoundedCornerShape(22.dp), tintColor = colors.glassSubtle) {
                    Text(
                        text = "Tap the + Playlist icon on any track in Discover to add it here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            itemsIndexed(playlistWithTracks.tracks, key = { _, t -> t.id }) { index, track ->
                val isActive = uiState.playback.currentTrack?.id == track.id
                GlassTrackRow(
                    track = track,
                    isActive = isActive,
                    isPlaying = isActive && uiState.playback.showPauseButton,
                    ecoMode = uiState.settings.ecoBatteryMode,
                    downloadProgress = uiState.downloadProgress[track.id],
                    activePositionMs = uiState.playback.positionMs,
                    activeDurationMs = uiState.playback.durationMs,
                    onPlayClick = { onPlayTrackAt(index) },
                    onDownloadClick = { onDownloadTrack(track) },
                    onAddToPlaylistClick = {},
                    onToggleFavoriteClick = { onToggleFavorite(track) },
                    onRemoveClick = { onRemoveTrack(track.id) }
                )
            }
        }
    }
}
