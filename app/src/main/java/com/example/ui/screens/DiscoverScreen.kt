package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.ui.components.AnimatedWaveformBars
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
import com.example.ui.components.LiquidSegmentItem
import com.example.ui.components.LiquidWaterSegmentedBar
import com.example.ui.components.LocalPlaybackPositionMsState
import com.example.ui.components.Neu3DCircularBadge
import com.example.ui.components.Neu3DIcon
import com.example.ui.components.PureWaterLiquidDroplet
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.theme.*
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
    onAutoRefreshHome: () -> Unit = {},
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

    // Periodically refresh Home feed & recommendations while visibly open and online
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val shouldAutoRefreshFeed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED) &&
        uiState.isOnline &&
        !uiState.settings.offlineOnlyMode
    LaunchedEffect(shouldAutoRefreshFeed, uiState.selectedCategory, uiState.settings.ecoBatteryMode) {
        if (!shouldAutoRefreshFeed) return@LaunchedEffect
        val intervalMs = if (uiState.settings.ecoBatteryMode) 300_000L else 180_000L
        while (true) {
            delay(intervalMs)
            onAutoRefreshHome()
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
        item(key = "header", contentType = "header") {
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
                    offlineOnly = uiState.settings.offlineOnlyMode,
                    isWeakConnection = uiState.isWeakConnection
                )
            }
        }

        // 2. Sculpted Floating 3D Neumorphic Search Capsule
        item(key = "home_search_shortcut", contentType = "search_bar") {
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("home_search_shortcut"),
                shape = RoundedCornerShape(27.dp),
                tintColor = colors.glassStrong,
                borderWidth = 1.2.dp,
                elevationShadow = if (colors.isDark) 14.dp else 7.dp,
                onClick = onOpenSearchTab
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 9.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Neu3DCircularBadge(
                        icon = Icons.Filled.Search,
                        tint = SoftLavender,
                        backgroundColor = SoftLavenderBg,
                        borderColor = SoftLavenderBorder,
                        size = 38.dp,
                        iconSize = 18.dp
                    )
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
                            .background(if (colors.isDark) SoftLightBlue.copy(alpha = 0.22f) else SoftLightBlueBg)
                            .border(
                                width = 0.9.dp,
                                color = if (colors.isDark) SoftLightBlue.copy(alpha = 0.45f) else SoftLightBlueBorder,
                                shape = CircleShape
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "HD",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SoftLightBlue
                        )
                    }
                }
            }
        }


        // 3. Sculpted 3D Neumorphic Glass Category Pills (Soft Light Blue, Mint, Lavender & Peach)
        item(key = "categories", contentType = "categories_row") {
            val categoryPalettes = remember {
                listOf(
                    Triple(SoftLightBlue, SoftLightBlueBg, SoftLightBlueBorder),
                    Triple(SoftMintGreen, SoftMintBg, SoftMintBorder),
                    Triple(SoftLavender, SoftLavenderBg, SoftLavenderBorder),
                    Triple(SoftPeachOrange, SoftPeachBg, SoftPeachBorder)
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    items = MusicCategory.entries,
                    key = { it.name },
                    contentType = { "category_chip" }
                ) { category ->
                    val selected = uiState.selectedCategory == category
                    val palette = categoryPalettes[category.ordinal % categoryPalettes.size]
                    val chipScaleState = animateFloatAsState(
                        targetValue = if (selected) 1.04f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = 0.46f,
                            stiffness = 240f
                        ),
                        label = "catChipScale_${category.name}"
                    )
                    GlassPanel(
                        shape = CircleShape,
                        tintColor = when {
                            selected && colors.isDark -> lerp(Color(0xFF101018), palette.first, 0.20f)
                            selected -> palette.second
                            colors.isDark -> Color(0xFF000000)
                            else -> lerp(colors.glassStrong, palette.second, 0.35f)
                        },
                        borderWidth = if (selected) 1.35.dp else 1.dp,
                        accentBorder = if (selected) palette.first.copy(alpha = 0.72f) else if (!colors.isDark) palette.third.copy(alpha = 0.78f) else null,
                        elevationShadow = if (selected) 7.dp else 4.dp,
                        waterTextureIntensity = if (selected) 0f else null,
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
                        modifier = Modifier
                            .graphicsLayer {
                                val s = chipScaleState.value
                                scaleX = s
                                scaleY = s
                            }
                            .testTag("category_chip_${category.name.lowercase()}")
                    ) {
                        if (selected) {
                            PureWaterLiquidDroplet(
                                modifier = Modifier.matchParentSize(),
                                shape = CircleShape,
                                animateAmbientRipple = false,
                                textureIntensity = 2.6f,
                                bubble3D = true,
                                ecoMode = uiState.settings.ecoBatteryMode
                            )
                        }
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                ),
                                color = if (selected) palette.first else if (colors.isDark) colors.textPrimary else lerp(DarkNavyTitle, palette.first, 0.35f)
                            )
                        }
                    }
                }
            }
        }

        // 4. Unified Sliding 4K Liquid Glass Segmented Era Switcher (1950s–Dec 2026)
        if (uiState.selectedCategory.supportsEraFilter && !uiState.settings.offlineOnlyMode) {
            item(key = "song_era_filter", contentType = "era_bar") {
                LiquidSegmentedEraBar(
                    selectedEra = uiState.selectedEra,
                    ecoMode = uiState.settings.ecoBatteryMode,
                    onSelectEra = onSelectEra
                )
            }
        }

        // 5. Compact 30%-Height Recently Played Strip
        if (recentPlayed.isNotEmpty()) {
            item(key = "home_recent_played_compact", contentType = "recent_strip") {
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Neu3DCircularBadge(
                                icon = AuraIcons.History,
                                tint = SoftGreen,
                                backgroundColor = SoftGreenBg,
                                borderColor = SoftGreenBorder,
                                size = 28.dp,
                                iconSize = 15.dp
                            )
                            Text(
                                text = "Recently Played",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                        }
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (colors.isDark) SoftLightBlue.copy(alpha = 0.9f) else SoftLightBlue,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onClearPlayHistory)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("home_clear_recent_play_button")
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(
                            items = recentPlayed.take(12),
                            key = { idx, t -> "recent_home_${t.id}_$idx" },
                            contentType = { _, _ -> "recent_card" }
                        ) { index, track ->
                            val isActive = uiState.playback.currentTrack?.id == track.id
                            CompactRecentPlayCard(
                                track = track,
                                isActive = isActive,
                                isPlaying = isActive && uiState.playback.showPauseButton,
                                ecoMode = uiState.settings.ecoBatteryMode,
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
            item(key = "home_trending_recommended", contentType = "trending_strip") {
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Neu3DCircularBadge(
                                icon = AuraIcons.MusicNote,
                                tint = SoftPeachOrange,
                                backgroundColor = SoftPeachBg,
                                borderColor = SoftPeachBorder,
                                size = 30.dp,
                                iconSize = 17.dp
                            )
                            Text(
                                text = recTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (uiState.isLoadingSuggestions && suggestedTracks.isEmpty()) {
                            Text(
                                text = "Loading…",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftPeachOrange
                            )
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
                            itemsIndexed(
                                items = suggestedTracks.take(16),
                                key = { idx, t -> "rec_home_${t.id}_$idx" },
                                contentType = { _, _ -> "trending_card" }
                            ) { index, track ->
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
        item(key = "section_header", contentType = "section_header") {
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
                    Neu3DCircularBadge(
                        icon = AuraIcons.MusicNote,
                        tint = SoftLavender,
                        backgroundColor = SoftLavenderBg,
                        borderColor = SoftLavenderBorder,
                        size = 30.dp,
                        iconSize = 16.dp
                    )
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
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (uiState.isLoadingCatalog) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = SoftLavender,
                        strokeWidth = 2.dp
                    )
                } else if (tracks.isNotEmpty()) {
                    GlassPanel(
                        shape = CircleShape,
                        tintColor = if (colors.isDark) SoftLightBlue.copy(alpha = 0.18f) else SoftLightBlueBg,
                        borderWidth = 0.9.dp,
                        accentBorder = SoftLightBlueBorder,
                        elevationShadow = 3.dp
                    ) {
                        Text(
                            text = "${tracks.size} songs",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = SoftLightBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // 11. Empty State or Liquid Glass Track Rows
        if (tracks.isEmpty() && !uiState.isLoadingCatalog) {
            item(key = "empty_discover", contentType = "empty_state") {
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
            itemsIndexed(
                items = tracks,
                key = { idx, t -> "${t.id}_$idx" },
                contentType = { _, _ -> "track_row" }
            ) { index, track ->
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
                    activeDurationMs = uiState.playback.durationMs
                )
            }

            if (!uiState.settings.offlineOnlyMode && uiState.selectedCategory != MusicCategory.FULL_MIXES && tracks.isNotEmpty()) {
                item(key = "auto_load_more_footer", contentType = "footer") {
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
    ecoMode: Boolean,
    onSelectEra: (SongEra) -> Unit
) {
    val eras = SongEra.entries
    val selectedIndex = eras.indexOf(selectedEra).coerceAtLeast(0)

    LiquidWaterSegmentedBar(
        items = eras.map { era ->
            LiquidSegmentItem(
                label = era.shortLabel,
                testTag = "era_chip_${era.name.lowercase()}",
                activeColor = SoftLightBlue
            )
        },
        selectedIndex = selectedIndex,
        ecoMode = ecoMode,
        onSelectIndex = { idx -> onSelectEra(eras[idx]) },
        height = 48.dp,
        outerCornerRadius = 24.dp,
        textStyle = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
    )
}

/**
 * Ultra-compact (~30% height) Liquid Glass Recently Played pill card for Home screen.
 */
@Composable
private fun LiveCompactPlaySubtitle(
    durationMs: Long,
    color: Color,
    isPlaying: Boolean,
    ecoMode: Boolean
) {
    val posMs = LocalPlaybackPositionMsState.current.value
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "${formatTimeMs(posMs)} / ${formatTimeMs(durationMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isPlaying) {
            AnimatedWaveformBars(
                isPlaying = true,
                ecoMode = ecoMode,
                barColor = color
            )
        }
    }
}

@Composable
private fun CompactRecentPlayCard(
    track: TrackEntity,
    isActive: Boolean,
    isPlaying: Boolean,
    ecoMode: Boolean = false,
    activeDurationMs: Long = 0L,
    onClick: () -> Unit
) {
    val colors = AuraGlassTheme.colors
    val effectiveDuration = if (isActive && activeDurationMs > 1_000L) activeDurationMs else track.durationMs
    val progressBrush = remember {
        Brush.horizontalGradient(listOf(SoftTeal, Color(0xFF2DD4BF)))
    }
    val posState = LocalPlaybackPositionMsState.current

    GlassPanel(
        modifier = Modifier
            .width(172.dp)
            .height(54.dp),
        shape = RoundedCornerShape(16.dp),
        tintColor = if (isActive) (if (colors.isDark) SoftTeal.copy(alpha = 0.22f) else SoftTealBg) else colors.glassMedium,
        borderWidth = if (isActive) 1.2.dp else 0.9.dp,
        accentBorder = if (isActive) SoftTeal else null,
        elevationShadow = if (isActive) 7.dp else 5.dp,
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
                            tint = if (colors.isDark) SoftTeal else Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isActive) SoftTeal else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isActive) {
                        LiveCompactPlaySubtitle(
                            durationMs = effectiveDuration,
                            color = SoftTeal,
                            isPlaying = isPlaying,
                            ecoMode = ecoMode
                        )
                    } else {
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

            if (isActive) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(2.dp)
                ) {
                    drawRect(color = colors.trackInactive, size = size)
                    val fraction = if (effectiveDuration > 0L) {
                        (posState.value.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    if (fraction > 0f) {
                        drawRect(
                            brush = progressBrush,
                            size = Size(width = size.width * fraction, height = size.height)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusGlassBadge(
    isOnline: Boolean,
    offlineOnly: Boolean,
    isWeakConnection: Boolean = false
) {
    val colors = AuraGlassTheme.colors
    val dotColor = when {
        offlineOnly -> colors.accentAmber
        isOnline && isWeakConnection -> colors.accentAmber
        isOnline -> colors.accentEmerald
        else -> colors.accentCoral
    }
    val label = when {
        offlineOnly -> stringResource(R.string.status_offline_only)
        isOnline && isWeakConnection -> "1-Bar Fast"
        isOnline -> stringResource(R.string.status_online)
        else -> stringResource(R.string.status_offline)
    }

    GlassPanel(
        shape = CircleShape,
        tintColor = if (colors.isDark) dotColor.copy(alpha = 0.16f) else Color(0xFFF6F9FF),
        borderWidth = 1.dp,
        accentBorder = dotColor.copy(alpha = 0.55f),
        elevationShadow = 4.dp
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
 * tight soft cast shadow + ultra-shallow 2-step micro-bevel wall + crisp elegant blue front face.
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

    val extrudeFar = if (colors.isDark) Color(0xFF0F2642) else Color(0xFF1E3A8A)
    val extrudeNear = if (colors.isDark) Color(0xFF1E40AF) else Color(0xFF2563EB)

    val frontFaceBrush = remember(colors.isDark) {
        if (colors.isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF93C5FD),
                    Color(0xFF60A5FA),
                    Color(0xFF3B82F6)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    ElegantAppTitleBlue,
                    Color(0xFF1D4ED8),
                    Color(0xFF2563EB)
                )
            )
        }
    }
    val castShadowStyle = remember(colors.isDark, baseStyle) {
        baseStyle.copy(
            color = if (colors.isDark) Color(0xFF3B82F6).copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f),
            shadow = Shadow(
                color = if (colors.isDark) Color(0xFF3B82F6).copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.15f),
                offset = Offset(1f, 1.5f),
                blurRadius = 3.5f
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
            style = castShadowStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .offset(x = 0.45.dp, y = 0.55.dp)
                .clearAndSetSemantics {}
        )
        // Ultra-shallow 10% 3D micro-bevel wall
        Text(
            text = text,
            style = baseStyle,
            color = extrudeFar,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .offset(x = 0.36.dp, y = 0.44.dp)
                .clearAndSetSemantics {}
        )
        Text(
            text = text,
            style = baseStyle,
            color = extrudeNear,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .offset(x = 0.18.dp, y = 0.22.dp)
                .clearAndSetSemantics {}
        )
        // Crisp pixel-aligned elegant blue 3D front face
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
 * subtle blue and purple gradient + glossy 3D glass sphere meniscus + extruded 3D music note glyph.
 */
@Composable
private fun AuraPlay3DMusicIcon(
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val density = LocalDensity.current
    val baseExtrudeColor = if (colors.isDark) Color(0xFF0F0E1E) else Color(0xFF312E81)
    val midSphereDeep = if (colors.isDark) Color(0xFF1E1B4B) else Color(0xFF4338CA)
    val noteDeepExtrude = if (colors.isDark) Color(0xFF0F0E1E) else Color(0xFF1E1B4B)
    val noteMidExtrude = if (colors.isDark) Color(0xFF1E1B4B) else Color(0xFF3730A3)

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

        // 2. Sculpted 3D glossy crystal sphere body with subtle blue and purple gradient
        Box(
            modifier = Modifier
                .size(42.dp)
                .then(
                    if (!colors.isDark) {
                        Modifier.shadow(
                            elevation = 10.dp,
                            shape = CircleShape,
                            ambientColor = SoftLogoBlue.copy(alpha = 0.45f),
                            spotColor = SoftLogoPurple.copy(alpha = 0.40f)
                        )
                    } else Modifier
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = if (colors.isDark) {
                            listOf(
                                Color(0xFF241E3D),
                                Color(0xFF141024),
                                Color(0xFF000000)
                            )
                        } else {
                            listOf(
                                SoftLogoBlue,
                                Color(0xFF818CF8),
                                SoftLogoPurple,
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
                                    Color.White.copy(alpha = 0.42f),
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
                                Color(0xFF3F355C),
                                Color(0xFF221A38),
                                Color(0xFF000000)
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.85f),
                                SoftLogoBlue.copy(alpha = 0.45f),
                                SoftLogoPurple.copy(alpha = 0.35f)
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
            // 3D. Front sculpted 3D music note face
            Icon(
                imageVector = AuraIcons.MusicNote,
                contentDescription = null,
                tint = if (colors.isDark) Color(0xFFE0E7FF) else Color.White,
                modifier = Modifier.size(22.dp)
            )
            // 3E. Top-left 3D specular rim glint
            Icon(
                imageVector = AuraIcons.MusicNote,
                contentDescription = null,
                tint = if (colors.isDark) SoftLogoBlue.copy(alpha = 0.45f) else Color(0xFFEEF2FF).copy(alpha = 0.65f),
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
            if (colors.isDark) SoftPeachOrange.copy(alpha = 0.22f) else SoftPeachBg
        } else {
            colors.glassMedium
        },
        borderWidth = if (isActive) 1.2.dp else 1.dp,
        accentBorder = if (isActive) SoftPeachOrange else if (!colors.isDark) SoftPeachBorder.copy(alpha = 0.6f) else null,
        elevationShadow = if (isActive) 7.dp else 5.dp,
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
                                    Color.Black.copy(alpha = 0.10f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.44f)
                                )
                            )
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(if (colors.isDark) Color(0xFF2C1910) else SoftPeachBg)
                        .border(
                            width = 0.7.dp,
                            color = if (colors.isDark) SoftPeachOrange.copy(alpha = 0.4f) else SoftPeachBorder,
                            shape = CircleShape
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (track.genre.isNotBlank()) track.genre else "Trending",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SoftPeachOrange,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(SoftPeachOrange, Color(0xFFFDBA74)))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActive && isPlaying) AuraIcons.Pause else AuraIcons.Play,
                        contentDescription = if (isActive && isPlaying) "Pause ${track.title}" else "Play ${track.title}",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Text(
                text = track.title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isActive) SoftPeachOrange else colors.textPrimary,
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
