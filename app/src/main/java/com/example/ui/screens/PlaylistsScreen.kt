package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.TrackEntity
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassTrackRow
import com.example.ui.components.Neu3DCircularBadge
import com.example.ui.components.Neu3DIcon
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatAlbumDuration
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.theme.*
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
    onDeletePlaylists: (Collection<Long>) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?) -> Unit,
    onDownloadPlaylistOffline: (PlaylistWithTracks) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddTracksToPlaylist: (Long, String, List<TrackEntity>) -> Unit,
    onRemoveTrackFromPlaylist: (Long, String) -> Unit,
    onRemoveTracksFromPlaylist: (Long, Collection<String>) -> Unit,
    onSearchSongsOnline: suspend (String) -> List<TrackEntity>,
    modifier: Modifier = Modifier
) {
    val activePlaylist = uiState.selectedPlaylist
    if (activePlaylist != null) {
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
            onAddTracks = { tracks ->
                onAddTracksToPlaylist(activePlaylist.playlist.id, activePlaylist.playlist.name, tracks)
            },
            onRemoveTrack = { trackId -> onRemoveTrackFromPlaylist(activePlaylist.playlist.id, trackId) },
            onRemoveTracks = { trackIds -> onRemoveTracksFromPlaylist(activePlaylist.playlist.id, trackIds) },
            onSearchSongsOnline = onSearchSongsOnline,
            modifier = modifier
        )
    } else {
        PlaylistsListContent(
            playlists = uiState.playlists,
            likedSongsPlaylist = uiState.likedSongsPlaylist,
            bottomInsetPadding = bottomInsetPadding,
            onCreatePlaylistClick = onCreatePlaylistClick,
            onOpenPlaylist = onOpenPlaylist,
            onDeletePlaylists = onDeletePlaylists,
            onPlayTracks = onPlayTracks,
            modifier = modifier
        )
    }
}

@Composable
private fun PlaylistsListContent(
    playlists: List<PlaylistWithTracks>,
    likedSongsPlaylist: PlaylistWithTracks,
    bottomInsetPadding: Dp,
    onCreatePlaylistClick: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onDeletePlaylists: (Collection<Long>) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    var isSelectMode by remember { mutableStateOf(false) }
    var selectedPlaylistIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    LaunchedEffect(playlists.size) {
        val validIds = playlists.map { it.playlist.id }.toSet()
        selectedPlaylistIds = selectedPlaylistIds.intersect(validIds)
        if (playlists.isEmpty()) isSelectMode = false
    }

    if (isSelectMode) {
        BackHandler {
            isSelectMode = false
            selectedPlaylistIds = emptySet()
        }
    }

    val allSelected = playlists.isNotEmpty() && selectedPlaylistIds.size == playlists.size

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
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Add, select & manage your playlists",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (playlists.isNotEmpty()) {
                        GlassPanel(
                            modifier = Modifier.testTag("playlists_select_mode_button"),
                            shape = CircleShape,
                            tintColor = if (isSelectMode) {
                                SoftRoseBg
                            } else {
                                colors.glassStrong
                            },
                            accentBorder = if (isSelectMode) {
                                SoftRosePink
                            } else {
                                Color(0xFFD0DEF4)
                            },
                            elevationShadow = 4.dp,
                            onClick = {
                                isSelectMode = !isSelectMode
                                selectedPlaylistIds = emptySet()
                            }
                        ) {
                            Text(
                                text = if (isSelectMode) "Cancel" else "Select",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSelectMode) SoftRosePink else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .shadow(
                                elevation = 6.dp,
                                shape = CircleShape,
                                ambientColor = SoftGreen.copy(alpha = 0.35f)
                            )
                            .clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(Color(0xFF28B57A), SoftGreen)))
                            .clickable(onClick = onCreatePlaylistClick)
                            .padding(horizontal = 15.dp, vertical = 10.dp)
                            .testTag("create_playlist_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "New",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        if (isSelectMode && playlists.isNotEmpty()) {
            item(key = "playlists_selection_bar") {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    tintColor = colors.accentCoral.copy(alpha = if (colors.isDark) 0.14f else 0.11f),
                    accentBorder = colors.accentCoral.copy(alpha = 0.55f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedPlaylistIds.size} selected",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassPanel(
                                modifier = Modifier.testTag("playlists_select_all_button"),
                                shape = CircleShape,
                                tintColor = colors.glassMedium,
                                onClick = {
                                    selectedPlaylistIds = if (allSelected) {
                                        emptySet()
                                    } else {
                                        playlists.map { it.playlist.id }.toSet()
                                    }
                                }
                            ) {
                                Text(
                                    text = if (allSelected) "Clear" else "Select All",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (selectedPlaylistIds.isNotEmpty()) colors.accentCoral else colors.glassSubtle
                                    )
                                    .clickable(enabled = selectedPlaylistIds.isNotEmpty()) {
                                        onDeletePlaylists(selectedPlaylistIds)
                                        selectedPlaylistIds = emptySet()
                                        isSelectMode = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("playlists_delete_selected_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = null,
                                        tint = if (selectedPlaylistIds.isNotEmpty()) colors.onAccent else colors.textMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Delete",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selectedPlaylistIds.isNotEmpty()) colors.onAccent else colors.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!isSelectMode) {
            item(key = "liked_songs_playlist_card") {
                val likedTracks = likedSongsPlaylist.tracks
                val likedDurationMs = likedTracks.sumOf { it.durationMs }
                val likedOfflineCount = likedTracks.count { it.isOfflineAvailable }
                GlassPanel(
                    modifier = Modifier.testTag("liked_songs_playlist_card"),
                    shape = RoundedCornerShape(24.dp),
                    tintColor = if (colors.isDark) SoftRosePink.copy(alpha = 0.14f) else colors.glassMedium,
                    accentBorder = if (colors.isDark) SoftRosePink.copy(alpha = 0.45f) else SoftRoseBorder.copy(alpha = 0.85f),
                    elevationShadow = 6.dp,
                    onClick = { onOpenPlaylist(PlaylistEntity.LIKED_SONGS_ID) }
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
                                .shadow(
                                    elevation = 6.dp,
                                    shape = RoundedCornerShape(18.dp),
                                    ambientColor = SoftRosePink.copy(alpha = 0.35f)
                                )
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    Brush.linearGradient(listOf(SoftRosePink, SoftLavender, SoftIndigo))
                                )
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(18.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Neu3DIcon(
                                icon = Icons.Filled.Favorite,
                                contentDescription = "Liked Songs",
                                tint = Color.White,
                                size = 30.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = likedSongsPlaylist.playlist.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (likedTracks.isEmpty()) {
                                    "Tap ♥ on any song to add it here"
                                } else {
                                    "Auto-synced liked songs • Tap to open"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (likedTracks.isEmpty()) {
                                        "0 songs"
                                    } else {
                                        "${likedTracks.size} songs • ${formatAlbumDuration(likedDurationMs)}"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = SoftRosePink
                                )
                                if (likedOfflineCount > 0) {
                                    Text(
                                        text = "• $likedOfflineCount offline",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = SoftGreen
                                    )
                                }
                            }
                        }
                        if (likedTracks.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .shadow(
                                        elevation = 6.dp,
                                        shape = CircleShape,
                                        ambientColor = SoftPurplePlayEnd.copy(alpha = 0.40f)
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(SoftPurplePlayStart, SoftPurplePlayEnd)
                                        )
                                    )
                                    .border(1.5.dp, SoftPurplePlayRing, CircleShape)
                                    .clickable { onPlayTracks(likedTracks, 0, false) }
                                    .testTag("play_liked_songs_playlist_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Neu3DIcon(
                                    icon = AuraIcons.Play,
                                    contentDescription = "Play Liked Songs",
                                    tint = Color.White,
                                    size = 20.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        if (playlists.isEmpty()) {
            item(key = "empty_playlists") {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    tintColor = colors.glassMedium,
                    elevationShadow = 6.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Neu3DCircularBadge(
                            icon = AuraIcons.QueueMusic,
                            tint = SoftIndigo,
                            backgroundColor = SoftIndigoBg,
                            borderColor = SoftIndigoBorder,
                            size = 56.dp,
                            iconSize = 28.dp
                        )
                        Text(
                            text = stringResource(R.string.empty_playlists_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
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
            items(
                items = playlists,
                key = { it.playlist.id },
                contentType = { "playlist_card" }
            ) { item ->
                val palette = auraPaletteForKey(item.playlist.accentKey, isDark = colors.isDark)
                val offlineCount = item.tracks.count { it.isOfflineAvailable }
                val coverTrack = item.tracks.firstOrNull()
                val isSelected = item.playlist.id in selectedPlaylistIds

                GlassPanel(
                    shape = RoundedCornerShape(24.dp),
                    tintColor = if (isSelectMode && isSelected) {
                        colors.accentCoral.copy(alpha = if (colors.isDark) 0.16f else 0.12f)
                    } else {
                        colors.glassMedium
                    },
                    accentBorder = if (isSelectMode && isSelected) {
                        colors.accentCoral.copy(alpha = 0.72f)
                    } else {
                        colors.accentPrimary.copy(alpha = 0.45f)
                    },
                    onClick = {
                        if (isSelectMode) {
                            selectedPlaylistIds = if (isSelected) {
                                selectedPlaylistIds - item.playlist.id
                            } else {
                                selectedPlaylistIds + item.playlist.id
                            }
                        } else {
                            onOpenPlaylist(item.playlist.id)
                        }
                    },
                    modifier = Modifier.testTag("playlist_card_${item.playlist.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSelectMode) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) colors.accentCoral else Color.Transparent)
                                    .border(
                                        width = 1.6.dp,
                                        color = if (isSelected) colors.accentCoral else colors.textMuted.copy(alpha = 0.65f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected playlist",
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                        }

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

                        if (!isSelectMode && item.tracks.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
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
    onAddTracks: (List<TrackEntity>) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onRemoveTracks: (Collection<String>) -> Unit,
    onSearchSongsOnline: suspend (String) -> List<TrackEntity>,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val isLikedSongsPlaylist = playlistWithTracks.playlist.id == PlaylistEntity.LIKED_SONGS_ID
    val coverTrack = playlistWithTracks.tracks.firstOrNull()
    var showAddSongsDialog by remember(playlistWithTracks.playlist.id) { mutableStateOf(false) }
    var isSelectMode by remember(playlistWithTracks.playlist.id) { mutableStateOf(false) }
    var selectedTrackIds by remember(playlistWithTracks.playlist.id) { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(playlistWithTracks.tracks.size) {
        val validIds = playlistWithTracks.tracks.map { it.id }.toSet()
        selectedTrackIds = selectedTrackIds.intersect(validIds)
        if (playlistWithTracks.tracks.isEmpty()) isSelectMode = false
    }

    BackHandler {
        if (isSelectMode) {
            isSelectMode = false
            selectedTrackIds = emptySet()
        } else {
            onBack()
        }
    }

    val allTracksSelected = playlistWithTracks.tracks.isNotEmpty() &&
        selectedTrackIds.size == playlistWithTracks.tracks.size

    if (showAddSongsDialog) {
        val existingIds = remember(playlistWithTracks.tracks) {
            playlistWithTracks.tracks.map { it.id }.toSet()
        }
        val candidatePool = remember(
            uiState.displayedHomeTracks,
            uiState.recentlyPlayedTracks,
            uiState.offlineTracks,
            uiState.allLibraryTracks,
            uiState.searchResults
        ) {
            (uiState.displayedHomeTracks +
                uiState.recentlyPlayedTracks +
                uiState.offlineTracks +
                uiState.allLibraryTracks +
                uiState.searchResults).distinctBy { it.id }
        }
        PlaylistAddSongsDialog(
            playlistName = playlistWithTracks.playlist.name,
            existingTrackIds = existingIds,
            candidateTracks = candidatePool,
            isOnlineAvailable = uiState.isOnline && !uiState.settings.offlineOnlyMode,
            onSearchOnline = onSearchSongsOnline,
            onConfirmAdd = onAddTracks,
            onDismiss = { showAddSongsDialog = false }
        )
    }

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
                    icon = if (isSelectMode) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (isSelectMode) "Exit select mode" else "Back to playlists",
                    onClick = {
                        if (isSelectMode) {
                            isSelectMode = false
                            selectedTrackIds = emptySet()
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.testTag("playlist_back_button")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassPanel(
                        modifier = Modifier.testTag("playlist_add_songs_button"),
                        shape = CircleShape,
                        tintColor = colors.accentEmerald.copy(alpha = if (colors.isDark) 0.16f else 0.14f),
                        accentBorder = colors.accentEmerald.copy(alpha = 0.55f),
                        onClick = { showAddSongsDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = colors.accentEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Add Songs",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentEmerald
                            )
                        }
                    }

                    if (playlistWithTracks.tracks.isNotEmpty()) {
                        GlassPanel(
                            modifier = Modifier.testTag("playlist_select_mode_button"),
                            shape = CircleShape,
                            tintColor = if (isSelectMode) {
                                colors.accentCoral.copy(alpha = 0.22f)
                            } else {
                                colors.glassMedium
                            },
                            accentBorder = if (isSelectMode) {
                                colors.accentCoral.copy(alpha = 0.65f)
                            } else {
                                colors.accentPrimary.copy(alpha = 0.40f)
                            },
                            onClick = {
                                isSelectMode = !isSelectMode
                                selectedTrackIds = emptySet()
                            }
                        ) {
                            Text(
                                text = if (isSelectMode) "Done" else "Select",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelectMode) colors.accentCoral else colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (!isSelectMode && !isLikedSongsPlaylist) {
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
            }
        }

        item(key = "detail_hero") {
            GlassPanel(
                shape = RoundedCornerShape(28.dp),
                tintColor = colors.glassMedium,
                accentBorder = if (isLikedSongsPlaylist) {
                    colors.accentCoral.copy(alpha = 0.65f)
                } else {
                    colors.accentPrimary.copy(alpha = 0.65f)
                }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isLikedSongsPlaylist && coverTrack == null) {
                            Box(
                                modifier = Modifier
                                    .size(82.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        Brush.linearGradient(listOf(colors.accentCoral, colors.accentPrimary))
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Favorite,
                                    contentDescription = "Liked Songs artwork",
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(82.dp)
                                    .clip(RoundedCornerShape(20.dp))
                            ) {
                                TrackArtwork(
                                    artworkUrl = coverTrack?.artworkUrl.orEmpty(),
                                    localKey = coverTrack?.localArtworkKey ?: playlistWithTracks.playlist.accentKey,
                                    contentDescription = "${playlistWithTracks.playlist.name} artwork",
                                    modifier = Modifier.matchParentSize()
                                )
                                if (isLikedSongsPlaylist) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(6.dp)
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(colors.accentCoral),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Favorite,
                                            contentDescription = null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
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

                    // Quick Add Songs & Select-to-Delete Song Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("playlist_hero_add_songs_button"),
                            shape = RoundedCornerShape(14.dp),
                            tintColor = colors.accentEmerald.copy(alpha = if (colors.isDark) 0.14f else 0.11f),
                            accentBorder = colors.accentEmerald.copy(alpha = 0.50f),
                            onClick = { showAddSongsDialog = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = colors.accentEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Add Songs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentEmerald
                                )
                            }
                        }

                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("playlist_hero_select_delete_button"),
                            shape = RoundedCornerShape(14.dp),
                            tintColor = if (isSelectMode) {
                                colors.accentCoral.copy(alpha = 0.22f)
                            } else {
                                colors.glassSubtle
                            },
                            accentBorder = if (playlistWithTracks.tracks.isNotEmpty()) {
                                colors.accentCoral.copy(alpha = if (isSelectMode) 0.72f else 0.35f)
                            } else {
                                null
                            },
                            onClick = if (playlistWithTracks.tracks.isNotEmpty()) {
                                {
                                    isSelectMode = !isSelectMode
                                    selectedTrackIds = emptySet()
                                }
                            } else {
                                null
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = null,
                                    tint = if (playlistWithTracks.tracks.isNotEmpty()) colors.accentCoral else colors.textMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isSelectMode) "Cancel Select" else "Select Delete",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (playlistWithTracks.tracks.isNotEmpty()) colors.accentCoral else colors.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isSelectMode && playlistWithTracks.tracks.isNotEmpty()) {
            item(key = "detail_selection_bar") {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    tintColor = colors.accentCoral.copy(alpha = if (colors.isDark) 0.14f else 0.11f),
                    accentBorder = colors.accentCoral.copy(alpha = 0.60f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedTrackIds.size} of ${playlistWithTracks.tracks.size} selected",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassPanel(
                                modifier = Modifier.testTag("playlist_songs_select_all_button"),
                                shape = CircleShape,
                                tintColor = colors.glassMedium,
                                onClick = {
                                    selectedTrackIds = if (allTracksSelected) {
                                        emptySet()
                                    } else {
                                        playlistWithTracks.tracks.map { it.id }.toSet()
                                    }
                                }
                            ) {
                                Text(
                                    text = if (allTracksSelected) "Clear" else "Select All",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (selectedTrackIds.isNotEmpty()) colors.accentCoral else colors.glassSubtle
                                    )
                                    .clickable(enabled = selectedTrackIds.isNotEmpty()) {
                                        onRemoveTracks(selectedTrackIds)
                                        selectedTrackIds = emptySet()
                                        isSelectMode = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("playlist_songs_delete_selected_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = null,
                                        tint = if (selectedTrackIds.isNotEmpty()) colors.onAccent else colors.textMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Delete (${selectedTrackIds.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selectedTrackIds.isNotEmpty()) colors.onAccent else colors.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (playlistWithTracks.tracks.isEmpty()) {
            item(key = "detail_empty") {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    tintColor = colors.glassSubtle
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isLikedSongsPlaylist) {
                                "No liked songs yet. Tap the heart icon on any song or select songs right now!"
                            } else {
                                "No songs in this playlist yet. Select songs right now to add them!"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                                )
                                .clickable { showAddSongsDialog = true }
                                .padding(horizontal = 18.dp, vertical = 11.dp)
                                .testTag("playlist_empty_add_songs_button")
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
                                    text = "Select & Add Songs",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onAccent
                                )
                            }
                        }
                    }
                }
            }
        } else {
            itemsIndexed(
                items = playlistWithTracks.tracks,
                key = { idx, t -> "${t.id}_$idx" },
                contentType = { _, _ -> if (isSelectMode) "selectable_track" else "track_row" }
            ) { index, track ->
                if (isSelectMode) {
                    val isSelected = track.id in selectedTrackIds
                    SelectablePlaylistTrackRow(
                        track = track,
                        isSelected = isSelected,
                        accentColor = colors.accentCoral,
                        onToggleSelect = {
                            selectedTrackIds = if (isSelected) {
                                selectedTrackIds - track.id
                            } else {
                                selectedTrackIds + track.id
                            }
                        },
                        modifier = Modifier.testTag("playlist_select_track_${track.id}")
                    )
                } else {
                    val isActive = uiState.playback.currentTrack?.id == track.id
                    GlassTrackRow(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && uiState.playback.showPauseButton,
                        ecoMode = uiState.settings.ecoBatteryMode,
                        downloadProgress = uiState.downloadProgress[track.id],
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
}
