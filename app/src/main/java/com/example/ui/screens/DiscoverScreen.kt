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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.remote.MusicCategory
import com.example.data.remote.SongEra
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassTrackRow
import com.example.ui.components.PureWaterLiquidDroplet
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.viewmodel.MusicUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onOpenSearchTab: () -> Unit,
    onSelectCategory: (MusicCategory) -> Unit,
    onRefreshCategorySection: (MusicCategory) -> Unit,
    onSelectEra: (SongEra) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?, String?) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddToPlaylistClick: (TrackEntity) -> Unit,
    onClearPlayHistory: () -> Unit,
    onRefreshHome: () -> Unit,
    onRefreshRecommendations: () -> Unit = {},
    onLoadMoreSongs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val tracks = uiState.displayedHomeTracks
    val suggestedTracks = uiState.displayedSuggestedTracks
    val recentPlayed = uiState.recentlyPlayedTracks

    val listState = rememberLazyListState()
    val pullRefreshState = rememberPullToRefreshState()
    val scope = rememberCoroutineScope()
    var lastTappedCategory by remember { mutableStateOf<MusicCategory?>(null) }
    var lastCategoryTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastHeaderTapTimeMs by remember { mutableLongStateOf(0L) }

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
                    // Sculpted 3D spherical water-prism emblem & extruded 3D music icon
                    AuraPlay3DMusicIcon(
                        modifier = Modifier.testTag("home_auraplay_3d_music_icon")
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        AuraPlay3DTitle(
                            text = stringResource(R.string.app_name),
                            modifier = Modifier.testTag("home_auraplay_3d_title")
                        )
                        if (uiState.settings.offlineOnlyMode) {
                            Text(
                                text = "Offline Vault • Zero data",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                        text = "Search any song, singer, DJ…",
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
                            colors.accentPrimary.copy(alpha = if (colors.isDark) 0.24f else 0.20f)
                        } else {
                            colors.glassMedium
                        },
                        borderWidth = if (selected) 1.25.dp else 1.dp,
                        accentBorder = if (selected) colors.accentPrimary else null,
                        elevationShadow = if (selected) 10.dp else 0.dp,
                        onClick = {
                            val now = SystemClock.elapsedRealtime()
                            val isDoubleTap = lastTappedCategory == category && (now - lastCategoryTapTimeMs) <= 450L
                            if (isDoubleTap) {
                                lastTappedCategory = null
                                lastCategoryTapTimeMs = 0L
                                onRefreshCategorySection(category)
                                scope.launch { listState.animateScrollToItem(0) }
                            } else {
                                lastTappedCategory = category
                                lastCategoryTapTimeMs = now
                                if (uiState.selectedCategory != category || uiState.isShowingTrendingRefresh) {
                                    onSelectCategory(category)
                                }
                            }
                        },
                        modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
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

        // 5. Compact 30%-Height Recently Played Strip
        if (recentPlayed.isNotEmpty()) {
            item(key = "home_recent_played_compact") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                                imageVector = AuraIcons.History,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Recently Played",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onClearPlayHistory)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("home_clear_recent_play_button")
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(recentPlayed.take(12), key = { _, t -> "recent_home_${t.id}" }) { index, track ->
                            val isActive = uiState.playback.currentTrack?.id == track.id
                            CompactRecentPlayCard(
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
        }

        // 5B. Trending Recommended Songs Strip (tailored for Hindi, Bhojpuri, Punjabi, Haryanvi, All Songs, etc.)
        if (!uiState.settings.offlineOnlyMode && (suggestedTracks.isNotEmpty() || uiState.isLoadingSuggestions)) {
            item(key = "home_trending_recommended") {
                val recTitle = when (uiState.selectedCategory) {
                    MusicCategory.ALL_SONGS, MusicCategory.LATEST_HITS, MusicCategory.FULL_MIXES ->
                        "Trending Recommended"
                    else -> "Trending ${uiState.selectedCategory.label} Recommended"
                }
                val recAlbumLabel = "${uiState.selectedCategory.label} Trending"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_trending_recommended_section"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentEmerald.copy(alpha = if (colors.isDark) 0.20f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Sparkles,
                                    contentDescription = null,
                                    tint = colors.accentEmerald,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                            Text(
                                text = recTitle,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (uiState.isLoadingSuggestions && suggestedTracks.isEmpty()) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                color = colors.accentEmerald,
                                strokeWidth = 1.6.dp
                            )
                        } else {
                            GlassPanel(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_refresh_recommendations_button"),
                                shape = CircleShape,
                                tintColor = colors.accentEmerald.copy(alpha = if (colors.isDark) 0.16f else 0.12f),
                                accentBorder = colors.accentEmerald.copy(alpha = 0.50f),
                                onClick = onRefreshRecommendations
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (uiState.isLoadingSuggestions) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(9.dp),
                                            color = colors.accentEmerald,
                                            strokeWidth = 1.4.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = AuraIcons.Shuffle,
                                            contentDescription = null,
                                            tint = colors.accentEmerald,
                                            modifier = Modifier.size(9.dp)
                                        )
                                    }
                                    Text(
                                        text = "Refresh",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accentEmerald
                                    )
                                }
                            }
                        }
                    }

                    if (suggestedTracks.isNotEmpty()) {
                        val recRowState = rememberLazyListState()
                        LaunchedEffect(suggestedTracks.firstOrNull()?.id, suggestedTracks.size) {
                            recRowState.scrollToItem(0)
                        }
                        LazyRow(
                            state = recRowState,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            itemsIndexed(suggestedTracks.take(16), key = { _, t -> "rec_home_${t.id}" }) { index, track ->
                                val isActive = uiState.playback.currentTrack?.id == track.id
                                TrendingRecommendedCard(
                                    track = track,
                                    isActive = isActive,
                                    isPlaying = isActive && uiState.playback.showPauseButton,
                                    onClick = {
                                        onPlayTracks(suggestedTracks, index, null, recAlbumLabel)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Songs Tracklist Header
        item(key = "section_header") {
            val eraPrefix = when {
                uiState.isShowingTrendingRefresh -> ""
                !uiState.selectedCategory.supportsEraFilter -> ""
                uiState.selectedEra == SongEra.NEW -> "2026 "
                uiState.selectedEra == SongEra.RETRO_2000S -> "2000s "
                uiState.selectedEra == SongEra.OLD -> "50s–90s "
                else -> ""
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        val now = SystemClock.elapsedRealtime()
                        if ((now - lastHeaderTapTimeMs) <= 450L) {
                            lastHeaderTapTimeMs = 0L
                            if (uiState.isShowingTrendingRefresh) {
                                onRefreshHome()
                            } else {
                                onRefreshCategorySection(uiState.selectedCategory)
                            }
                        } else {
                            lastHeaderTapTimeMs = now
                        }
                    }
                    .testTag("section_header_double_tap"),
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
                        text = when {
                            uiState.settings.offlineOnlyMode -> "Offline Ready (${tracks.size})"
                            uiState.isShowingTrendingRefresh -> {
                                if (uiState.selectedCategory == MusicCategory.ALL_SONGS ||
                                    uiState.selectedCategory == MusicCategory.LATEST_HITS
                                ) {
                                    "New & Trending"
                                } else {
                                    "New & Trending ${uiState.selectedCategory.label}"
                                }
                            }
                            uiState.selectedCategory == MusicCategory.ALL_SONGS -> "${eraPrefix}All Songs"
                            else -> "$eraPrefix${uiState.selectedCategory.label} Songs"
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
                                    text = "Loading more songs…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentPrimary
                                )
                            } else if (!uiState.hasMoreCatalogSongs) {
                                Text(
                                    text = "Pull down for fresh New & Trending",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                            } else {
                                Text(
                                    text = "Scroll up to load more songs",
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

            // Sliding 100% pure crystal-clear liquid water droplet indicator
            PureWaterLiquidDroplet(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animatedIndex * slotWidthPx
                    },
                shape = RoundedCornerShape(18.dp),
                motionPhase = animatedIndex,
                animateAmbientRipple = true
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
 * Ultra-compact (~30% height) Liquid Glass Recently Played pill card for Home screen.
 */
@Composable
private fun CompactRecentPlayCard(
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
        modifier = Modifier
            .width(172.dp)
            .height(54.dp),
        shape = RoundedCornerShape(16.dp),
        tintColor = if (isActive) colors.accentPrimary.copy(alpha = if (colors.isDark) 0.22f else 0.14f) else colors.glassMedium,
        borderWidth = if (isActive) 1.15.dp else 0.9.dp,
        accentBorder = if (isActive) colors.accentPrimary else null,
        elevationShadow = if (isActive) 6.dp else 2.dp,
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 7.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    TrackArtwork(
                        artworkUrl = track.artworkUrl,
                        localKey = track.localArtworkKey,
                        contentDescription = track.title,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isActive && isPlaying) AuraIcons.Pause else AuraIcons.Play,
                            contentDescription = null,
                            tint = if (colors.isDark) colors.accentPrimary else Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isActive) colors.accentPrimary else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isActive) {
                            "${formatTimeMs(activePositionMs)} / ${formatTimeMs(effectiveDuration)}"
                        } else {
                            track.artist
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) colors.accentPrimary else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(colors.trackInactive)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressFrac)
                            .height(2.dp)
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

/**
 * Sleek, subtle 10%-depth 3D wordmark exclusively for the Home screen "AuraPlay" title:
 * tight soft cast shadow + ultra-shallow 2-step micro-bevel wall + crisp high-contrast
 * crystal-gradient front face.
 */
@Composable
private fun AuraPlay3DTitle(
    text: String,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val baseStyle = MaterialTheme.typography.headlineMedium.copy(
        fontSize = 28.sp,
        lineHeight = 33.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.5).sp
    )

    val extrudeFar = if (colors.isDark) Color(0xFF0A3A5C) else Color(0xFF0E456B)
    val extrudeNear = if (colors.isDark) Color(0xFF1584B8) else Color(0xFF167CB3)

    val frontFaceBrush = if (colors.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF9DF7FF),
                colors.accentPrimary,
                colors.accentEmerald
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0B2540),
                Color(0xFF006D9E),
                Color(0xFF00B4D8)
            )
        )
    }

    Box(
        modifier = modifier.padding(bottom = 1.dp, end = 1.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        // Subtle 10%-depth tight cast shadow
        Text(
            text = text,
            style = baseStyle.copy(
                color = if (colors.isDark) Color(0xFF00D4FF).copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f),
                shadow = Shadow(
                    color = if (colors.isDark) Color(0xFF00D4FF).copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.18f),
                    offset = Offset(1f, 1.5f),
                    blurRadius = 3.5f
                )
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .offset(x = 0.45.dp, y = 0.55.dp)
                .clearAndSetSemantics {}
        )
        // Ultra-shallow 10% 3D micro-bevel wall
        val extrudeSteps = listOf(
            Triple(0.36.dp, 0.44.dp, extrudeFar),
            Triple(0.18.dp, 0.22.dp, extrudeNear)
        )
        extrudeSteps.forEach { (dx, dy, col) ->
            Text(
                text = text,
                style = baseStyle,
                color = col,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .offset(x = dx, y = dy)
                    .clearAndSetSemantics {}
            )
        }
        // Crisp pixel-aligned high-contrast 3D front face
        Text(
            text = text,
            style = baseStyle.copy(brush = frontFaceBrush),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Tactile sculpted 3D music icon sphere beside the Home screen "AuraPlay" title:
 * extruded 3D cylinder base + multi-stop 3D spherical lighting orb + top-left glass meniscus gloss +
 * multi-layered extruded 3D music note glyph inside.
 */
@Composable
private fun AuraPlay3DMusicIcon(
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val density = LocalDensity.current
    val baseExtrudeColor = if (colors.isDark) Color(0xFF020202) else lerp(colors.accentPrimary, Color(0xFF041426), 0.62f)
    val midSphereDeep = lerp(colors.accentEmerald, Color(0xFF06253A), 0.55f)
    val noteDeepExtrude = if (colors.isDark) Color(0xFF030303) else lerp(colors.accentPrimary, Color(0xFF031424), 0.78f)
    val noteMidExtrude = if (colors.isDark) Color(0xFF0D0D0F) else lerp(colors.accentPrimary, Color(0xFF082E4A), 0.55f)

    Box(
        modifier = modifier
            .size(46.dp)
            .graphicsLayer {
                rotationX = 9f
                rotationY = -7f
                cameraDistance = 14f * density.density
            },
        contentAlignment = Alignment.Center
    ) {
        // 1. Extruded 3D pedestal base underneath sphere
        Box(
            modifier = Modifier
                .size(42.dp)
                .offset(x = 1.5.dp, y = 2.6.dp)
                .clip(CircleShape)
                .background(baseExtrudeColor)
        )

        // 2. Sculpted 3D glossy crystal sphere body (pure obsidian black in Dark Mode)
        Box(
            modifier = Modifier
                .size(42.dp)
                .then(
                    if (!colors.isDark) {
                        Modifier.shadow(
                            elevation = 10.dp,
                            shape = CircleShape,
                            ambientColor = colors.accentPrimary.copy(alpha = 0.55f),
                            spotColor = colors.accentEmerald.copy(alpha = 0.45f)
                        )
                    } else Modifier
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = if (colors.isDark) {
                            listOf(
                                Color(0xFF101012),
                                Color(0xFF050506),
                                Color(0xFF000000)
                            )
                        } else {
                            listOf(
                                Color(0xFF28B8DC),
                                colors.accentPrimary,
                                colors.accentEmerald,
                                midSphereDeep
                            )
                        }
                    )
                )
                .drawWithContent {
                    drawContent()
                    if (!colors.isDark) {
                        drawOval(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.36f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height * 0.44f
                            ),
                            topLeft = Offset(size.width * 0.16f, size.height * 0.06f),
                            size = Size(size.width * 0.68f, size.height * 0.34f)
                        )
                    }
                }
                .border(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        colors = if (colors.isDark) {
                            listOf(
                                Color(0xFF28282B),
                                Color(0xFF141416),
                                Color(0xFF000000)
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.85f),
                                colors.accentPrimary.copy(alpha = 0.42f),
                                Color.Black.copy(alpha = 0.35f)
                            )
                        }
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            // 3A. Music note cast shadow
            Icon(
                imageVector = AuraIcons.MusicNote,
                contentDescription = null,
                tint = Color.Black.copy(alpha = if (colors.isDark) 0.72f else 0.45f),
                modifier = Modifier
                    .size(22.dp)
                    .offset(x = 1.4.dp, y = 2.6.dp)
            )
            // 3B. Deep 3D extruded bevel
            Icon(
                imageVector = AuraIcons.MusicNote,
                contentDescription = null,
                tint = noteDeepExtrude,
                modifier = Modifier
                    .size(22.dp)
                    .offset(x = 0.9.dp, y = 1.65.dp)
            )
            // 3C. Mid 3D extruded bevel
            Icon(
                imageVector = AuraIcons.MusicNote,
                contentDescription = null,
                tint = noteMidExtrude,
                modifier = Modifier
                    .size(22.dp)
                    .offset(x = 0.45.dp, y = 0.85.dp)
            )
            // 3D. Front sculpted 3D music note face (luminous cyan in Dark Mode, crisp white in Light Mode)
            Icon(
                imageVector = AuraIcons.MusicNote,
                contentDescription = null,
                tint = if (colors.isDark) colors.accentPrimary else Color.White,
                modifier = Modifier.size(22.dp)
            )
            // 3E. Top-left 3D specular rim glint
            Icon(
                imageVector = AuraIcons.MusicNote,
                contentDescription = null,
                tint = if (colors.isDark) colors.accentEmerald.copy(alpha = 0.45f) else Color(0xFFE8FDFF).copy(alpha = 0.55f),
                modifier = Modifier
                    .size(22.dp)
                    .offset(x = (-0.45).dp, y = (-0.55).dp)
            )
        }
    }
}

@Composable
private fun TrendingRecommendedCard(
    track: TrackEntity,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val colors = AuraGlassTheme.colors
    GlassPanel(
        modifier = Modifier
            .width(112.dp)
            .testTag("trending_recommended_card_${track.id}"),
        shape = RoundedCornerShape(16.dp),
        tintColor = if (isActive) {
            colors.accentPrimary.copy(alpha = if (colors.isDark) 0.22f else 0.16f)
        } else {
            colors.glassMedium
        },
        borderWidth = if (isActive) 1.2.dp else 1.dp,
        accentBorder = if (isActive) colors.accentPrimary else colors.accentEmerald.copy(alpha = if (colors.isDark) 0.36f else 0.42f),
        elevationShadow = if (isActive) 7.dp else 3.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp)
                    .clip(RoundedCornerShape(11.dp))
            ) {
                TrackArtwork(
                    artworkUrl = track.artworkUrl,
                    localKey = track.localArtworkKey,
                    contentDescription = track.title,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.12f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.48f)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(colors.elevated.copy(alpha = 0.88f))
                        .padding(horizontal = 5.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = if (track.genre.isNotBlank()) track.genre else "Trending",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(25.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActive && isPlaying) AuraIcons.Pause else AuraIcons.Play,
                        contentDescription = if (isActive && isPlaying) "Pause ${track.title}" else "Play ${track.title}",
                        tint = colors.onAccent,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }

            Text(
                text = track.title,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) colors.accentPrimary else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} • ${formatTimeMs(track.durationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
