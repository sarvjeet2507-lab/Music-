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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.data.remote.MusicAlbum
import com.example.data.remote.MusicArtist
import com.example.ui.components.DynamicAuraBackground
import com.example.ui.components.GlassCircleIconButton
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassTrackRow
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.viewmodel.MusicUiState

@Composable
fun ArtistAvatarCard(
    artist: MusicArtist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    Column(
        modifier = modifier
            .width(56.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
            .testTag("artist_card_${artist.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (colors.isDark) Color(0xFF0A0C10) else colors.glassMedium)
                .border(
                    width = 1.6.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            if (colors.isDark) colors.accentPrimary.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.95f),
                            colors.accentPrimary,
                            colors.accentEmerald
                        )
                    ),
                    shape = CircleShape
                )
                .padding(2.5.dp)
        ) {
            TrackArtwork(
                artworkUrl = artist.imageUrl,
                localKey = artist.localArtworkKey,
                contentDescription = artist.name,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
        Text(
            text = artist.name,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailOverlay(
    artist: MusicArtist,
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    isRefreshingArtist: Boolean,
    isLoadingMoreArtist: Boolean,
    hasMoreArtistSongs: Boolean,
    onDismiss: () -> Unit,
    onRefreshArtist: () -> Unit,
    onLoadMoreArtistSongs: () -> Unit,
    onToggleLofiFilter: (Boolean) -> Unit,
    onOpenAlbum: (MusicAlbum) -> Unit,
    onPlayAlbum: (MusicAlbum) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?, String?) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddToPlaylistClick: (TrackEntity) -> Unit
) {
    val colors = AuraGlassTheme.colors
    val lofiOnly = uiState.artistLofiFilterEnabled
    val displayedTracks = if (lofiOnly) artist.lofiTracks else artist.tracks
    val sessionLabel = if (lofiOnly) "${artist.name} • All Lo-Fi" else "${artist.name} • New & Trending"
    val listState = rememberLazyListState()
    val pullRefreshState = rememberPullToRefreshState()

    val shouldAutoLoadMore by remember(
        displayedTracks.size,
        uiState.isLoadingArtist,
        isLoadingMoreArtist,
        hasMoreArtistSongs,
        lofiOnly,
        uiState.settings.offlineOnlyMode
    ) {
        derivedStateOf {
            if (uiState.settings.offlineOnlyMode ||
                uiState.isLoadingArtist ||
                isLoadingMoreArtist ||
                !hasMoreArtistSongs ||
                displayedTracks.isEmpty()
            ) {
                false
            } else {
                val layoutInfo = listState.layoutInfo
                val totalItems = layoutInfo.totalItemsCount
                val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                totalItems > 0 && lastVisibleIndex >= totalItems - 5
            }
        }
    }

    LaunchedEffect(shouldAutoLoadMore, displayedTracks.size, lofiOnly) {
        if (shouldAutoLoadMore) {
            onLoadMoreArtistSongs()
        }
    }

    BackHandler(onBack = onDismiss)

    Box(modifier = Modifier.fillMaxSize()) {
        DynamicAuraBackground(
            artworkKey = artist.localArtworkKey,
            artworkUrl = artist.imageUrl,
            dynamicBlurEnabled = uiState.settings.dynamicBlurEnabled,
            ecoMode = uiState.settings.ecoBatteryMode,
            isPlaying = uiState.playback.isPlaying
        )

        PullToRefreshBox(
            isRefreshing = isRefreshingArtist,
            onRefresh = onRefreshArtist,
            state = pullRefreshState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("artist_pull_to_refresh"),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullRefreshState,
                    isRefreshing = isRefreshingArtist,
                    containerColor = colors.elevated,
                    color = colors.accentPrimary,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = bottomInsetPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "artist_top_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassCircleIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back from singer profile",
                        onClick = onDismiss,
                        modifier = Modifier.testTag("artist_detail_back_button")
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
                                imageVector = if (lofiOnly) AuraIcons.SoundWave else AuraIcons.ArtistMic,
                                contentDescription = null,
                                tint = if (lofiOnly) colors.accentEmerald else colors.accentPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (lofiOnly) "ALL LO-FI SONGS" else "NEW & TRENDING • ALL SONGS",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.size(44.dp))
                }
            }

            // Singer Hero Card
            item(key = "artist_hero_card") {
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
                            Box(
                                modifier = Modifier
                                    .size(90.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 2.dp,
                                        brush = Brush.linearGradient(listOf(colors.accentPrimary, colors.accentEmerald)),
                                        shape = CircleShape
                                    )
                                    .padding(3.dp)
                            ) {
                                TrackArtwork(
                                    artworkUrl = artist.imageUrl,
                                    localKey = artist.localArtworkKey,
                                    contentDescription = artist.name,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = artist.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = artist.name,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (artist.followersLabel.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = artist.followersLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${artist.tracks.size} New & Trending songs • ${artist.lofiTracks.size} Lo-Fi",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentEmerald
                                )
                            }
                        }

                        // New & Trending All Songs vs Lo-Fi Songs Pill Switcher
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassPanel(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("artist_tab_all_songs"),
                                shape = RoundedCornerShape(16.dp),
                                tintColor = if (!lofiOnly) colors.accentPrimary.copy(alpha = 0.22f) else colors.glassSubtle,
                                accentBorder = if (!lofiOnly) colors.accentPrimary else null,
                                onClick = { onToggleLofiFilter(false) }
                            ) {
                                Text(
                                    text = "All Songs (${artist.tracks.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (!lofiOnly) colors.accentPrimary else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(vertical = 10.dp, horizontal = 8.dp)
                                )
                            }

                            GlassPanel(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("artist_tab_lofi_songs"),
                                shape = RoundedCornerShape(16.dp),
                                tintColor = if (lofiOnly) colors.accentEmerald.copy(alpha = 0.22f) else colors.glassSubtle,
                                accentBorder = if (lofiOnly) colors.accentEmerald else null,
                                onClick = { onToggleLofiFilter(true) }
                            ) {
                                Text(
                                    text = "All Lo-Fi (${artist.lofiTracks.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (lofiOnly) colors.accentEmerald else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(vertical = 10.dp, horizontal = 8.dp)
                                )
                            }
                        }

                        // Play All / Shuffle Buttons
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
                                    .clickable(enabled = displayedTracks.isNotEmpty()) {
                                        onPlayTracks(displayedTracks, 0, false, sessionLabel)
                                    }
                                    .padding(vertical = 12.dp)
                                    .testTag("artist_play_all_button"),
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
                                        text = if (lofiOnly) "Play Lo-Fi" else "Play All",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onAccent
                                    )
                                }
                            }

                            GlassPanel(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("artist_shuffle_button"),
                                shape = RoundedCornerShape(18.dp),
                                tintColor = colors.glassStrong,
                                onClick = {
                                    if (displayedTracks.isNotEmpty()) {
                                        onPlayTracks(displayedTracks, 0, true, sessionLabel)
                                    }
                                }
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

            if (uiState.isLoadingArtist && displayedTracks.isEmpty()) {
                item(key = "artist_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = colors.accentPrimary)
                            Text(
                                text = "Loading ${artist.name} songs & Lo-Fi mixes…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                // Dedicated "All Lo-Fi Songs" section directly inside every Singer / Artist Profile
                if (!lofiOnly && artist.lofiTracks.isNotEmpty()) {
                    item(key = "artist_lofi_section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = AuraIcons.SoundWave,
                                    contentDescription = null,
                                    tint = colors.accentEmerald,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "All Lo-Fi Songs",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                GlassPanel(
                                    shape = CircleShape,
                                    tintColor = colors.accentEmerald.copy(alpha = if (colors.isDark) 0.16f else 0.14f),
                                    accentBorder = colors.accentEmerald.copy(alpha = 0.45f)
                                ) {
                                    Text(
                                        text = "${artist.lofiTracks.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accentEmerald,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            GlassPanel(
                                modifier = Modifier.testTag("artist_lofi_see_all_button"),
                                shape = CircleShape,
                                tintColor = colors.glassMedium,
                                accentBorder = colors.accentEmerald.copy(alpha = 0.55f),
                                onClick = { onToggleLofiFilter(true) }
                            ) {
                                Text(
                                    text = "See All",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentEmerald,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    item(key = "artist_lofi_section_row") {
                        val previewLofi = remember(artist.lofiTracks) { artist.lofiTracks.take(15) }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.testTag("artist_lofi_horizontal_row")
                        ) {
                            itemsIndexed(
                                items = previewLofi,
                                key = { idx, t -> "lofi_preview_${t.id}_$idx" }
                            ) { idx, track ->
                                val isActive = uiState.playback.currentTrack?.id == track.id
                                ArtistLofiSongCard(
                                    track = track,
                                    isActive = isActive,
                                    isPlaying = isActive && uiState.playback.showPauseButton,
                                    onClick = {
                                        onPlayTracks(
                                            artist.lofiTracks,
                                            idx,
                                            false,
                                            "${artist.name} • All Lo-Fi"
                                        )
                                    }
                                )
                            }

                            item(key = "artist_lofi_view_all_card") {
                                GlassPanel(
                                    modifier = Modifier
                                        .width(126.dp)
                                        .height(176.dp)
                                        .testTag("artist_lofi_view_all_card"),
                                    shape = RoundedCornerShape(20.dp),
                                    tintColor = colors.accentEmerald.copy(alpha = if (colors.isDark) 0.12f else 0.10f),
                                    accentBorder = colors.accentEmerald.copy(alpha = 0.55f),
                                    onClick = { onToggleLofiFilter(true) }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(colors.accentEmerald, colors.accentPrimary)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = AuraIcons.SoundWave,
                                                contentDescription = "See all Lo-Fi songs",
                                                tint = colors.onAccent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = "All Lo-Fi",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${artist.lofiTracks.size}+ songs",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.accentEmerald,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Singer Albums Row
                if (artist.albums.isNotEmpty() && !lofiOnly) {
                    item(key = "artist_albums_header") {
                        Text(
                            text = "${artist.name} Albums",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                    }
                    item(key = "artist_albums_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(artist.albums, key = { it.id }) { album ->
                                GlassAlbumCard(
                                    album = album,
                                    onOpenAlbum = { onOpenAlbum(album) },
                                    onPlayAlbum = { onPlayAlbum(album) }
                                )
                            }
                        }
                    }
                }

                item(key = "artist_tracks_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (lofiOnly) "${artist.name} — All Lo-Fi Songs" else "New & Trending • All Songs",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (displayedTracks.isNotEmpty()) {
                            GlassPanel(
                                shape = CircleShape,
                                tintColor = colors.glassMedium
                            ) {
                                Text(
                                    text = "${displayedTracks.size} songs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (lofiOnly) colors.accentEmerald else colors.accentPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (displayedTracks.isEmpty()) {
                    item(key = "artist_empty_tracks") {
                        GlassPanel(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            tintColor = colors.glassSubtle
                        ) {
                            Text(
                                text = if (lofiOnly) {
                                    "No Lo-Fi versions found for ${artist.name} right now. Pull down to refresh or switch to All Songs."
                                } else {
                                    "No songs loaded yet for ${artist.name}. Pull down to refresh or check your internet connection."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(displayedTracks, key = { idx, t -> "art_${lofiOnly}_${t.id}_$idx" }) { index, track ->
                        val isActive = uiState.playback.currentTrack?.id == track.id
                        GlassTrackRow(
                            track = track,
                            isActive = isActive,
                            isPlaying = isActive && uiState.playback.showPauseButton,
                            ecoMode = uiState.settings.ecoBatteryMode,
                            downloadProgress = uiState.downloadProgress[track.id],
                            activePositionMs = uiState.playback.positionMs,
                            activeDurationMs = uiState.playback.durationMs,
                            onPlayClick = { onPlayTracks(displayedTracks, index, null, sessionLabel) },
                            onDownloadClick = { onDownloadTrack(track) },
                            onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                            onToggleFavoriteClick = { onToggleFavorite(track) }
                        )
                    }

                    if (!uiState.settings.offlineOnlyMode) {
                        item(key = "artist_load_more_footer") {
                            val footerAccent = if (lofiOnly) colors.accentEmerald else colors.accentPrimary
                            GlassPanel(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("artist_load_more_footer"),
                                shape = RoundedCornerShape(20.dp),
                                tintColor = if (isLoadingMoreArtist) {
                                    footerAccent.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
                                } else {
                                    colors.glassSubtle
                                },
                                borderWidth = 1.dp,
                                accentBorder = if (isLoadingMoreArtist) footerAccent.copy(alpha = 0.55f) else null
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp, horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isLoadingMoreArtist) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            color = footerAccent,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = if (lofiOnly) {
                                                "Loading more ${artist.name} Lo-Fi songs…"
                                            } else {
                                                "Loading more ${artist.name} songs…"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = footerAccent
                                        )
                                    } else if (!hasMoreArtistSongs) {
                                        Text(
                                            text = if (lofiOnly) {
                                                "Showing all ${displayedTracks.size} Lo-Fi songs"
                                            } else {
                                                "Showing all ${displayedTracks.size} New & Trending songs"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textSecondary
                                        )
                                    } else {
                                        Text(
                                            text = if (lofiOnly) {
                                                "Scroll up to load more ${artist.name} Lo-Fi songs"
                                            } else {
                                                "Scroll up to load more ${artist.name} songs"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textSecondary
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
}

@Composable
private fun ArtistLofiSongCard(
    track: TrackEntity,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val colors = AuraGlassTheme.colors
    GlassPanel(
        modifier = Modifier
            .width(138.dp)
            .height(176.dp)
            .testTag("artist_lofi_card_${track.id}"),
        shape = RoundedCornerShape(20.dp),
        tintColor = if (isActive) {
            colors.accentEmerald.copy(alpha = if (colors.isDark) 0.18f else 0.14f)
        } else {
            colors.glassMedium
        },
        accentBorder = if (isActive) {
            colors.accentEmerald.copy(alpha = 0.78f)
        } else {
            colors.accentEmerald.copy(alpha = 0.28f)
        },
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                TrackArtwork(
                    artworkUrl = track.artworkUrl,
                    localKey = track.localArtworkKey,
                    contentDescription = track.title,
                    modifier = Modifier.fillMaxSize()
                )

                // Soft bottom scrim for icon contrast
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.58f))
                            )
                        )
                )

                // Subtle Lo-Fi badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "LO-FI",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentEmerald
                    )
                }

                // Play / Pause circle button
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) {
                                Brush.linearGradient(listOf(colors.accentEmerald, colors.accentPrimary))
                            } else {
                                Brush.linearGradient(
                                    listOf(
                                        colors.accentEmerald.copy(alpha = 0.90f),
                                        colors.accentEmerald.copy(alpha = 0.72f)
                                    )
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) AuraIcons.Pause else AuraIcons.Play,
                        contentDescription = if (isPlaying) "Pause Lo-Fi track" else "Play Lo-Fi track",
                        tint = colors.onAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isActive) colors.accentEmerald else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
