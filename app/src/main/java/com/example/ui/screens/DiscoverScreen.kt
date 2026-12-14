package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.remote.MusicAlbum
import com.example.data.remote.MusicArtist
import com.example.data.remote.MusicCategory
import com.example.data.remote.SingerGroup
import com.example.data.remote.SongEra
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassTrackRow
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatAlbumDuration
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.viewmodel.MusicUiState

private val SUGGESTION_VIBES = listOf(
    "All Mix", "2026 New", "50s–90s Gold", "2000s Hits",
    "Romantic", "Sad & Soul", "Party DJ", "Bhakti & Sufi",
    "New Hindi", "Old Hindi", "Bhojpuri", "Punjabi", "Haryanvi",
    "Bollywood", "South", "Superhit BGM", "English Global",
    "Regional", "Gym Boost", "Lo-Fi", "Phonk", "Hip-Hop"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onOpenSearchTab: () -> Unit,
    onSelectCategory: (MusicCategory) -> Unit,
    onSelectEra: (SongEra) -> Unit,
    onSelectSingerGroup: (SingerGroup) -> Unit,
    onOpenArtist: (MusicArtist, Boolean) -> Unit,
    onConnectSpotify: () -> Unit,
    onSuggestNewMusic: (String) -> Unit,
    onOpenAlbum: (MusicAlbum) -> Unit,
    onPlayAlbum: (MusicAlbum) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?, String?) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddToPlaylistClick: (TrackEntity) -> Unit,
    onClearPlayHistory: () -> Unit,
    onRefreshHome: () -> Unit,
    onLoadMoreSongs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val tracks = uiState.displayedHomeTracks
    val albums = uiState.displayedCatalogAlbums
    val suggested = uiState.displayedSuggestedTracks
    val recentPlayed = uiState.recentlyPlayedTracks

    val listState = rememberLazyListState()
    val pullRefreshState = rememberPullToRefreshState()

    // Automatically load more unique non-repeating songs when user scrolls up toward the bottom
    val shouldAutoLoadMore by remember(
        tracks.size,
        uiState.isLoadingCatalog,
        uiState.isLoadingMoreCatalog,
        uiState.hasMoreCatalogSongs,
        uiState.settings.offlineOnlyMode,
        uiState.selectedCategory
    ) {
        derivedStateOf {
            if (uiState.settings.offlineOnlyMode ||
                uiState.selectedCategory == MusicCategory.FULL_MIXES ||
                uiState.isLoadingCatalog ||
                uiState.isLoadingMoreCatalog ||
                !uiState.hasMoreCatalogSongs ||
                tracks.isEmpty()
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

    LaunchedEffect(shouldAutoLoadMore, tracks.size) {
        if (shouldAutoLoadMore) {
            onLoadMoreSongs()
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshingHome,
        onRefresh = onRefreshHome,
        state = pullRefreshState,
        modifier = modifier
            .fillMaxSize()
            .testTag("home_pull_to_refresh"),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullRefreshState,
                isRefreshing = uiState.isRefreshingHome,
                containerColor = colors.elevated,
                color = colors.accentPrimary,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = bottomInsetPadding
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Minimal Crystal Liquid Glass Header (Quick Controls live inside Settings)
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Liquid water-prism emblem droplet
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .shadow(
                                elevation = if (colors.isDark) 14.dp else 8.dp,
                                shape = CircleShape,
                                ambientColor = colors.accentPrimary.copy(alpha = 0.40f),
                                spotColor = colors.accentEmerald.copy(alpha = 0.35f)
                            )
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(colors.accentPrimary, colors.accentEmerald)
                                )
                            )
                            .drawWithContent {
                                drawContent()
                                drawCircle(
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.55f),
                                            Color.Transparent
                                        ),
                                        startY = 0f,
                                        endY = size.height * 0.55f
                                    ),
                                    radius = size.minDimension * 0.42f,
                                    center = Offset(size.width * 0.5f, size.height * 0.28f)
                                )
                            }
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.65f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AuraIcons.MusicNote,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.settings.offlineOnlyMode) {
                                "Offline Vault • Zero data"
                            } else {
                                "All Songs 1950s–Dec 2026 • No Repeats"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                StatusGlassBadge(
                    isOnline = uiState.isOnline && !uiState.settings.offlineOnlyMode,
                    offlineOnly = uiState.settings.offlineOnlyMode
                )
            }
        }

        // 2. Sculpted Floating Liquid Search Capsule
        item(key = "home_search_shortcut") {
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("home_search_shortcut"),
                shape = RoundedCornerShape(27.dp),
                tintColor = colors.glassStrong,
                borderWidth = 1.15.dp,
                elevationShadow = if (colors.isDark) 14.dp else 10.dp,
                onClick = onOpenSearchTab
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 10.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.accentPrimary.copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                            .border(
                                width = 0.8.dp,
                                color = colors.accentPrimary.copy(alpha = 0.45f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Open Search",
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Search any song 1950s–Dec 2026, singer, Bhakti, DJ…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentEmerald.copy(alpha = if (colors.isDark) 0.18f else 0.12f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "HD",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentEmerald
                        )
                    }
                }
            }
        }

        // 3. Sculpted Liquid Glass Category Droplets
        item(key = "categories") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MusicCategory.entries, key = { it.name }) { category ->
                    val selected = uiState.selectedCategory == category
                    GlassPanel(
                        shape = CircleShape,
                        tintColor = if (selected) {
                            colors.accentPrimary.copy(alpha = if (colors.isDark) 0.26f else 0.20f)
                        } else {
                            colors.glassMedium
                        },
                        borderWidth = if (selected) 1.25.dp else 1.dp,
                        accentBorder = if (selected) colors.accentPrimary else null,
                        elevationShadow = if (selected) 10.dp else 0.dp,
                        onClick = { onSelectCategory(category) },
                        modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentPrimary)
                                )
                            }
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.accentPrimary else colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // 4. Unified Sliding Liquid Glass Segmented Era Switcher (1950s–Dec 2026)
        if (uiState.selectedCategory.supportsEraFilter && !uiState.settings.offlineOnlyMode) {
            item(key = "song_era_filter") {
                LiquidSegmentedEraBar(
                    selectedEra = uiState.selectedEra,
                    onSelectEra = onSelectEra
                )
            }
        }

        // 5. Prime Liquid Glass Hero Stage (Featured Full-Length Mix right up front)
        if (tracks.isNotEmpty()) {
            item(key = "hero_banner") {
                val heroTrack = tracks.first()
                val totalCollectionMs = tracks.sumOf { it.durationMs }
                val sessionTitle = if (uiState.settings.offlineOnlyMode) {
                    "Download List"
                } else {
                    "${uiState.selectedCategory.label} Full Album Mix"
                }

                LiquidHeroStageCard(
                    heroTrack = heroTrack,
                    categoryLabel = uiState.selectedCategory.label,
                    trackCount = tracks.size,
                    totalCollectionMs = totalCollectionMs,
                    onPlayAll = { onPlayTracks(tracks, 0, false, sessionTitle) },
                    onShuffle = { onPlayTracks(tracks, 0, true, sessionTitle) }
                )
            }
        }

        // 6. Recently Played Carousel
        if (recentPlayed.isNotEmpty()) {
            item(key = "home_recent_played_header") {
                LiquidSectionHeader(
                    icon = AuraIcons.History,
                    title = "Recently Played",
                    trailingText = "Clear",
                    onTrailingClick = onClearPlayHistory,
                    trailingTag = "home_clear_recent_play_button"
                )
            }

            item(key = "home_recent_played_carousel") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(recentPlayed.take(12), key = { _, t -> "recent_home_${t.id}" }) { index, track ->
                        val isActive = uiState.playback.currentTrack?.id == track.id
                        SuggestedTrackGlassCard(
                            track = track,
                            isActive = isActive,
                            isPlaying = isActive && uiState.playback.showPauseButton,
                            activePositionMs = uiState.playback.positionMs,
                            activeDurationMs = uiState.playback.durationMs,
                            onClick = {
                                onPlayTracks(recentPlayed, index, null, "Recently Played")
                            }
                        )
                    }
                }
            }
        }

        // 7. Music Albums Horizontal Liquid Glass Carousel
        if (albums.isNotEmpty() && !uiState.settings.offlineOnlyMode) {
            item(key = "albums_section_header") {
                LiquidSectionHeader(
                    icon = AuraIcons.AlbumDisc,
                    title = "${uiState.selectedCategory.label} Albums",
                    trailingText = "${albums.size} albums"
                )
            }

            item(key = "albums_carousel") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(albums, key = { it.id }) { album ->
                        GlassAlbumCard(
                            album = album,
                            onOpenAlbum = { onOpenAlbum(album) },
                            onPlayAlbum = { onPlayAlbum(album) }
                        )
                    }
                }
            }
        }

        // 8. Top Singers & Lo-Fi Artists Hub
        if (!uiState.settings.offlineOnlyMode) {
            item(key = "all_singers_header") {
                LiquidSectionHeader(
                    icon = AuraIcons.ArtistMic,
                    title = if (uiState.selectedSingerGroup == SingerGroup.LOFI) {
                        "Lo-Fi • All Singers"
                    } else {
                        "Top Singers & Artists"
                    },
                    trailingText = "${uiState.featuredSingersForGroup.size} artists"
                )
            }

            item(key = "singer_group_filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(SingerGroup.entries, key = { it.name }) { group ->
                        val selected = uiState.selectedSingerGroup == group
                        GlassPanel(
                            shape = CircleShape,
                            tintColor = if (selected) {
                                colors.accentEmerald.copy(alpha = if (colors.isDark) 0.24f else 0.18f)
                            } else {
                                colors.glassMedium
                            },
                            accentBorder = if (selected) colors.accentEmerald else null,
                            onClick = { onSelectSingerGroup(group) },
                            modifier = Modifier.testTag("singer_group_${group.name.lowercase()}")
                        ) {
                            Text(
                                text = group.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.accentEmerald else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            item(key = "all_singers_carousel") {
                val openInLofiMode = uiState.selectedSingerGroup == SingerGroup.LOFI
                LazyRow(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    items(uiState.featuredSingersForGroup, key = { it.id }) { artist ->
                        ArtistAvatarCard(
                            artist = artist,
                            onClick = { onOpenArtist(artist, openInLofiMode) }
                        )
                    }
                }
            }

            // Sleek Compact Full-Length Catalog / Spotify Strip
            item(key = "spotify_catalog_strip") {
                val spotify = uiState.spotifySession
                GlassPanel(
                    shape = RoundedCornerShape(24.dp),
                    tintColor = colors.glassMedium,
                    accentBorder = colors.accentEmerald.copy(alpha = 0.55f),
                    elevationShadow = if (colors.isDark) 10.dp else 6.dp,
                    onClick = {
                        if (spotify.isConnected && uiState.spotifySavedTracks.isNotEmpty()) {
                            onPlayTracks(uiState.spotifySavedTracks, 0, false, "Spotify Liked Songs")
                        } else {
                            onConnectSpotify()
                        }
                    },
                    modifier = Modifier.testTag("home_spotify_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.accentEmerald.copy(alpha = 0.18f))
                                .border(
                                    width = 1.dp,
                                    color = colors.accentEmerald.copy(alpha = 0.45f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AuraIcons.SpotifyWaves,
                                contentDescription = "Spotify Catalog",
                                tint = colors.accentEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (spotify.isConnected) {
                                    "Spotify • ${spotify.displayName.ifBlank { "Synced Library" }}"
                                } else {
                                    "Full-Length Catalog Active"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (spotify.isConnected) {
                                    "${uiState.spotifySavedTracks.size} Liked • ${uiState.spotifyPlaylists.size} Playlists"
                                } else {
                                    "Spotify alternative active • Tap to optionally link Spotify"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.accentEmerald.copy(alpha = 0.18f))
                                .border(
                                    width = 0.8.dp,
                                    color = colors.accentEmerald.copy(alpha = 0.5f),
                                    shape = CircleShape
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (spotify.isConnected) "Play" else "Link",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentEmerald
                            )
                        }
                    }
                }
            }

            if (uiState.spotifyPlaylists.isNotEmpty()) {
                item(key = "spotify_playlists_carousel") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.spotifyPlaylists, key = { it.id }) { spPlaylist ->
                            GlassAlbumCard(
                                album = spPlaylist,
                                onOpenAlbum = { onOpenAlbum(spPlaylist) },
                                onPlayAlbum = { onPlayAlbum(spPlaylist) }
                            )
                        }
                    }
                }
            }
        }

        // 9. Suggest New Music Liquid Glass Deck
        item(key = "suggest_new_music_section") {
            GlassPanel(
                shape = RoundedCornerShape(28.dp),
                tintColor = colors.glassMedium,
                accentBorder = colors.accentEmerald.copy(alpha = 0.50f),
                elevationShadow = if (colors.isDark) 12.dp else 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Suggest New Music",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Fresh full-length discoveries picked for you",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }

                        LiquidActionPill(
                            text = "Fresh Mix",
                            isLoading = uiState.isLoadingSuggestions,
                            icon = AuraIcons.Sparkles,
                            onClick = { onSuggestNewMusic(uiState.selectedSuggestionVibe) },
                            modifier = Modifier.testTag("suggest_new_music_button")
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(SUGGESTION_VIBES, key = { it }) { vibe ->
                            val selected = uiState.selectedSuggestionVibe == vibe
                            GlassPanel(
                                shape = CircleShape,
                                tintColor = if (selected) {
                                    colors.accentEmerald.copy(alpha = 0.22f)
                                } else {
                                    colors.glassSubtle
                                },
                                accentBorder = if (selected) colors.accentEmerald else null,
                                onClick = { onSuggestNewMusic(vibe) },
                                modifier = Modifier.testTag("suggest_vibe_${vibe.lowercase().replace(" ", "_")}")
                            ) {
                                Text(
                                    text = vibe,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) colors.accentEmerald else colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    if (suggested.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                            itemsIndexed(suggested.take(20), key = { _, t -> "sugg_${t.id}" }) { index, track ->
                                val isActive = uiState.playback.currentTrack?.id == track.id
                                SuggestedTrackGlassCard(
                                    track = track,
                                    isActive = isActive,
                                    isPlaying = isActive && uiState.playback.showPauseButton,
                                    activePositionMs = uiState.playback.positionMs,
                                    activeDurationMs = uiState.playback.durationMs,
                                    onClick = {
                                        onPlayTracks(suggested, index, null, "Suggested New • ${uiState.selectedSuggestionVibe}")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 10. Full Songs Tracklist Header
        item(key = "section_header") {
            val eraPrefix = when {
                !uiState.selectedCategory.supportsEraFilter -> ""
                uiState.selectedEra == SongEra.NEW -> "2026 "
                uiState.selectedEra == SongEra.RETRO_2000S -> "2000s "
                uiState.selectedEra == SongEra.OLD -> "50s–90s "
                else -> ""
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(colors.accentPrimary.copy(alpha = if (colors.isDark) 0.18f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AuraIcons.MusicNote,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = if (uiState.settings.offlineOnlyMode) {
                            "Offline Ready (${tracks.size})"
                        } else {
                            "$eraPrefix${uiState.selectedCategory.label} Full Songs"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (uiState.isLoadingCatalog) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = colors.accentPrimary,
                        strokeWidth = 2.dp
                    )
                } else if (tracks.isNotEmpty()) {
                    GlassPanel(
                        shape = CircleShape,
                        tintColor = colors.glassMedium
                    ) {
                        Text(
                            text = "${tracks.size} songs",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // 11. Empty State or Liquid Glass Track Rows
        if (tracks.isEmpty() && !uiState.isLoadingCatalog) {
            item(key = "empty_discover") {
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    tintColor = colors.glassMedium
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AuraIcons.MusicNote,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (uiState.settings.offlineOnlyMode) {
                                "No downloaded tracks yet"
                            } else {
                                "No tracks loaded yet"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Pull down to refresh music, switch category above, or import audio in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        } else {
            val albumLabel = "${uiState.selectedCategory.label} Full Songs"
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
                val isActive = uiState.playback.currentTrack?.id == track.id
                GlassTrackRow(
                    track = track,
                    isActive = isActive,
                    isPlaying = isActive && uiState.playback.showPauseButton,
                    ecoMode = uiState.settings.ecoBatteryMode,
                    downloadProgress = uiState.downloadProgress[track.id],
                    onPlayClick = { onPlayTracks(tracks, index, null, albumLabel) },
                    onDownloadClick = { onDownloadTrack(track) },
                    onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                    onToggleFavoriteClick = { onToggleFavorite(track) },
                    activePositionMs = uiState.playback.positionMs,
                    activeDurationMs = uiState.playback.durationMs
                )
            }

            if (!uiState.settings.offlineOnlyMode && uiState.selectedCategory != MusicCategory.FULL_MIXES && tracks.isNotEmpty()) {
                item(key = "auto_load_more_footer") {
                    GlassPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auto_load_songs_footer"),
                        shape = RoundedCornerShape(22.dp),
                        tintColor = if (uiState.isLoadingMoreCatalog) {
                            colors.accentPrimary.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
                        } else {
                            colors.glassSubtle
                        },
                        borderWidth = 1.dp,
                        accentBorder = if (uiState.isLoadingMoreCatalog) colors.accentPrimary.copy(alpha = 0.55f) else null
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 13.dp, horizontal = 16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (uiState.isLoadingMoreCatalog) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = colors.accentPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Auto-loading more unique songs…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentPrimary
                                )
                            } else if (!uiState.hasMoreCatalogSongs) {
                                Text(
                                    text = "All unique songs loaded • Pull down to refresh",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            } else {
                                Text(
                                    text = "Scroll up to auto-load more unique songs",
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

/**
 * Unified Liquid Water Glass Segmented Bar for 1950s–Dec 2026 Era switching
 * with a GPU-composited sliding droplet indicator.
 */
@Composable
private fun LiquidSegmentedEraBar(
    selectedEra: SongEra,
    onSelectEra: (SongEra) -> Unit
) {
    val colors = AuraGlassTheme.colors
    val eras = SongEra.entries
    val selectedIndex = eras.indexOf(selectedEra).coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 320f
        ),
        label = "eraDropletSlide"
    )
    val density = LocalDensity.current

    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(22.dp),
        tintColor = colors.glassMedium,
        borderWidth = 1.dp
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val slotWidth = maxWidth / eras.size
            val slotWidthPx = with(density) { slotWidth.toPx() }

            // Sliding liquid emerald water droplet indicator
            Box(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animatedIndex * slotWidthPx
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.accentEmerald.copy(alpha = if (colors.isDark) 0.34f else 0.24f),
                                colors.accentPrimary.copy(alpha = if (colors.isDark) 0.20f else 0.14f)
                            )
                        )
                    )
                    .drawWithContent {
                        drawContent()
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (colors.isDark) 0.34f else 0.78f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height * 0.48f
                            ),
                            topLeft = Offset(size.width * 0.08f, 1.5f),
                            size = Size(size.width * 0.84f, size.height * 0.44f),
                            cornerRadius = CornerRadius(size.height * 0.45f, size.height * 0.45f)
                        )
                    }
                    .border(
                        width = 1.dp,
                        color = colors.accentEmerald.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(18.dp)
                    )
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                eras.forEach { era ->
                    val selected = era == selectedEra
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { onSelectEra(era) }
                            .testTag("era_chip_${era.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = era.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colors.accentEmerald else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Luminous Liquid Glass Hero Stage featuring ambient internal artwork reflection,
 * beveled album art, and sculpted hydro-gradient Play All & Shuffle pills.
 */
@Composable
private fun LiquidHeroStageCard(
    heroTrack: TrackEntity,
    categoryLabel: String,
    trackCount: Int,
    totalCollectionMs: Long,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit
) {
    val colors = AuraGlassTheme.colors
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        tintColor = colors.glassStrong,
        borderWidth = 1.25.dp,
        accentBorder = colors.accentPrimary.copy(alpha = 0.72f),
        elevationShadow = if (colors.isDark) 20.dp else 14.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle ambient artwork reflection embedded inside the glass card
            TrackArtwork(
                artworkUrl = heroTrack.artworkUrl,
                localKey = heroTrack.localArtworkKey,
                contentDescription = null,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(if (colors.isDark) 0.16f else 0.08f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                colors.glassStrong.copy(alpha = if (colors.isDark) 0.80f else 0.88f),
                                colors.glassMedium.copy(alpha = if (colors.isDark) 0.45f else 0.72f)
                            )
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Glossy beveled artwork frame
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .shadow(
                            elevation = 12.dp,
                            shape = RoundedCornerShape(22.dp),
                            ambientColor = colors.accentPrimary.copy(alpha = 0.35f)
                        )
                        .clip(RoundedCornerShape(22.dp))
                        .border(
                            width = 1.25.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.75f),
                                    colors.accentPrimary.copy(alpha = 0.35f)
                                )
                            ),
                            shape = RoundedCornerShape(22.dp)
                        )
                ) {
                    TrackArtwork(
                        artworkUrl = heroTrack.artworkUrl,
                        localKey = heroTrack.localArtworkKey,
                        contentDescription = "Featured track art",
                        modifier = Modifier.matchParentSize()
                    )
                }

                Spacer(modifier = Modifier.width(15.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentPrimary.copy(alpha = if (colors.isDark) 0.22f else 0.13f))
                            .border(
                                width = 0.8.dp,
                                color = colors.accentPrimary.copy(alpha = 0.45f),
                                shape = CircleShape
                            )
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${categoryLabel.uppercase()} • ${formatAlbumDuration(totalCollectionMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = heroTrack.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${heroTrack.artist} • $trackCount full songs",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(11.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        LiquidActionPill(
                            text = stringResource(R.string.action_play_all),
                            icon = AuraIcons.Play,
                            onClick = onPlayAll,
                            modifier = Modifier.testTag("hero_play_all_button")
                        )

                        GlassPanel(
                            shape = CircleShape,
                            tintColor = colors.glassStrong,
                            onClick = onShuffle,
                            modifier = Modifier.testTag("hero_shuffle_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Shuffle,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.action_shuffle),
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
private fun LiquidActionPill(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false
) {
    val colors = AuraGlassTheme.colors
    Box(
        modifier = modifier
            .shadow(
                elevation = if (colors.isDark) 10.dp else 6.dp,
                shape = CircleShape,
                ambientColor = colors.accentPrimary.copy(alpha = 0.45f)
            )
            .clip(CircleShape)
            .background(
                Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald))
            )
            .drawWithContent {
                drawContent()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.40f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.50f
                    ),
                    topLeft = Offset(size.width * 0.08f, 1.5f),
                    size = Size(size.width * 0.84f, size.height * 0.45f),
                    cornerRadius = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                )
            }
            .border(
                width = 0.85.dp,
                color = Color.White.copy(alpha = 0.55f),
                shape = CircleShape
            )
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = colors.onAccent,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onAccent
            )
        }
    }
}

@Composable
private fun LiquidSectionHeader(
    icon: ImageVector,
    title: String,
    trailingText: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    trailingTag: String? = null
) {
    val colors = AuraGlassTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.accentPrimary.copy(alpha = if (colors.isDark) 0.18f else 0.12f))
                    .border(
                        width = 0.8.dp,
                        color = colors.accentPrimary.copy(alpha = 0.35f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.accentPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!trailingText.isNullOrBlank()) {
            val pillMod = if (trailingTag != null) Modifier.testTag(trailingTag) else Modifier
            GlassPanel(
                shape = CircleShape,
                tintColor = colors.glassMedium,
                onClick = onTrailingClick,
                modifier = pillMod
            ) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (onTrailingClick != null) colors.textSecondary else colors.accentPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun SuggestedTrackGlassCard(
    track: TrackEntity,
    isActive: Boolean,
    isPlaying: Boolean,
    activePositionMs: Long = 0L,
    activeDurationMs: Long = 0L,
    onClick: () -> Unit
) {
    val colors = AuraGlassTheme.colors
    val effectiveDuration = if (isActive && activeDurationMs > 1_000L) activeDurationMs else track.durationMs
    val progressFrac = if (isActive && effectiveDuration > 0L) {
        (activePositionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
    } else 0f

    GlassPanel(
        modifier = Modifier.width(154.dp),
        shape = RoundedCornerShape(24.dp),
        tintColor = if (isActive) colors.accentPrimary.copy(alpha = if (colors.isDark) 0.22f else 0.14f) else colors.glassMedium,
        borderWidth = if (isActive) 1.25.dp else 1.dp,
        accentBorder = if (isActive) colors.accentPrimary else null,
        elevationShadow = if (isActive) 12.dp else 4.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(9.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
                    .clip(RoundedCornerShape(16.dp))
            ) {
                TrackArtwork(
                    artworkUrl = track.artworkUrl,
                    localKey = track.localArtworkKey,
                    contentDescription = track.title,
                    modifier = Modifier.matchParentSize()
                )
                // Soft bottom scrim so play droplet & live bar pop cleanly
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.14f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.42f)
                                )
                            )
                        )
                )
                // Frosted liquid timer pill
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(colors.elevated.copy(alpha = 0.88f))
                        .border(
                            width = 0.7.dp,
                            color = Color.White.copy(alpha = 0.5f),
                            shape = CircleShape
                        )
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isActive) {
                            "${formatTimeMs(activePositionMs)} / ${formatTimeMs(effectiveDuration)}"
                        } else {
                            "${track.genre} • ${formatTimeMs(effectiveDuration)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Floating Play/Pause water droplet
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                        .size(34.dp)
                        .shadow(elevation = 6.dp, shape = CircleShape)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(colors.accentPrimary, colors.accentEmerald)))
                        .border(width = 0.8.dp, color = Color.White.copy(alpha = 0.6f), shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActive && isPlaying) AuraIcons.Pause else AuraIcons.Play,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (isActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFrac)
                                .height(3.dp)
                                .background(
                                    Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                                )
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (isActive) colors.accentPrimary else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusGlassBadge(
    isOnline: Boolean,
    offlineOnly: Boolean
) {
    val colors = AuraGlassTheme.colors
    val dotColor = when {
        offlineOnly -> colors.accentAmber
        isOnline -> colors.accentEmerald
        else -> colors.accentCoral
    }
    val label = when {
        offlineOnly -> stringResource(R.string.status_offline_only)
        isOnline -> stringResource(R.string.status_online)
        else -> stringResource(R.string.status_offline)
    }

    GlassPanel(
        shape = CircleShape,
        tintColor = dotColor.copy(alpha = if (colors.isDark) 0.16f else 0.13f),
        accentBorder = dotColor.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = 0.26f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = dotColor
            )
        }
    }
}
