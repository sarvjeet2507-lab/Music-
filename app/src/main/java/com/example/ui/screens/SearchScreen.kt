package com.example.ui.screens

import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.text.BreakIterator
import kotlinx.coroutines.delay
import com.example.R
import com.example.data.local.PlaybackNetworkMode
import com.example.data.local.TrackEntity
import com.example.data.remote.MusicAlbum
import com.example.data.remote.MusicArtist
import com.example.data.remote.SingerGroup
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassTrackRow
import com.example.ui.components.LiquidSegmentItem
import com.example.ui.components.LiquidWaterSegmentedBar
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatAlbumDuration
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.viewmodel.MusicUiState

private val QUICK_SEARCH_TAGS = listOf(
    "2026 New Hindi",
    "50s–90s Gold",
    "2000s Bollywood",
    "Romantic 2026",
    "Sad & Soul",
    "Party DJ 2026",
    "Ghazal Classics",
    "English 2026",
    "Bhojpuri 2026",
    "Punjabi 2026",
    "Haryanvi 2026",
    "South & BGM",
    "Regional India",
    "Gym Workout",
    "Arijit Singh Lo-Fi"
)

@Composable
fun SearchScreen(
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectNetworkMode: (PlaybackNetworkMode) -> Unit,
    onDeleteSearchHistory: (String) -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearPlayHistory: () -> Unit,
    onSelectSingerGroup: (SingerGroup) -> Unit,
    onOpenArtist: (MusicArtist, Boolean) -> Unit,
    onOpenAlbum: (MusicAlbum) -> Unit,
    onPlayAlbum: (MusicAlbum) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?, String?) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddToPlaylistClick: (TrackEntity) -> Unit,
    autoFocusSearch: Boolean = false,
    onAutoFocusConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val tracks = uiState.displayedSearchTracks
    val albums = uiState.searchAlbums
    val matchedArtists = uiState.searchArtists
    val searchHistory = uiState.searchHistory
    val recentlyPlayed = uiState.recentlyPlayedTracks
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var isSearchFocused by remember { mutableStateOf(false) }

    var textFieldValue by remember {
        mutableStateOf(
            TextFieldValue(
                text = uiState.searchQuery,
                selection = TextRange(uiState.searchQuery.length)
            )
        )
    }
    var lastDispatchedQuery by remember { mutableStateOf(uiState.searchQuery) }
    var lastLocalEditMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(uiState.searchQuery) {
        val elapsedSinceEdit = System.currentTimeMillis() - lastLocalEditMs
        if (uiState.searchQuery != lastDispatchedQuery &&
            uiState.searchQuery != textFieldValue.text &&
            (lastLocalEditMs == 0L || elapsedSinceEdit > 280L)
        ) {
            lastDispatchedQuery = uiState.searchQuery
            textFieldValue = TextFieldValue(
                text = uiState.searchQuery,
                selection = TextRange(uiState.searchQuery.length)
            )
        }
    }

    val dispatchLocalQuery: (TextFieldValue) -> Unit = { newVal ->
        lastLocalEditMs = System.currentTimeMillis()
        lastDispatchedQuery = newVal.text
        textFieldValue = newVal
        onSearchQueryChange(newVal.text)
    }

    val showIme: () -> Unit = {
        keyboardController?.show()
        view.post {
            val target = view.findFocus() ?: view
            val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    val openKeyboard: () -> Unit = {
        runCatching { searchFocusRequester.requestFocus() }
        showIme()
    }

    val performBackspaceSingle: () -> Unit = {
        val currentText = textFieldValue.text
        if (currentText.isNotEmpty()) {
            val rawStart = textFieldValue.selection.start.coerceIn(0, currentText.length)
            val rawEnd = textFieldValue.selection.end.coerceIn(0, currentText.length)
            val newText: String
            val newCursorPos: Int
            if (rawStart != rawEnd) {
                val minSel = minOf(rawStart, rawEnd)
                val maxSel = maxOf(rawStart, rawEnd)
                newText = currentText.removeRange(minSel, maxSel)
                newCursorPos = minSel
            } else {
                val deleteEnd = if (rawStart > 0) rawStart else currentText.length
                val iterator = BreakIterator.getCharacterInstance().apply { setText(currentText) }
                val prevBoundary = iterator.preceding(deleteEnd)
                val deleteStart = if (prevBoundary != BreakIterator.DONE) prevBoundary else (deleteEnd - 1).coerceAtLeast(0)
                newText = currentText.removeRange(deleteStart, deleteEnd)
                newCursorPos = deleteStart
            }
            dispatchLocalQuery(
                TextFieldValue(
                    text = newText,
                    selection = TextRange(newCursorPos.coerceIn(0, newText.length))
                )
            )
        }
        openKeyboard()
    }

    val performBackspaceLong: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        dispatchLocalQuery(TextFieldValue("", TextRange.Zero))
        openKeyboard()
    }

    LaunchedEffect(autoFocusSearch) {
        if (autoFocusSearch) {
            delay(180L)
            openKeyboard()
            onAutoFocusConsumed()
        }
    }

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
        item(key = "search_header", contentType = "header") {
            Text(
                text = stringResource(R.string.search_screen_title),
                style = MaterialTheme.typography.displaySmall,
                color = colors.textPrimary
            )
        }

        // Water Liquid Glass Search Input
        item(key = "search_input_bar", contentType = "search_input") {
            val rowInteractionSource = remember { MutableInteractionSource() }
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("search_input_container"),
                shape = RoundedCornerShape(28.dp),
                tintColor = colors.glassStrong,
                accentBorder = if (isSearchFocused || textFieldValue.text.isNotBlank()) colors.accentPrimary else colors.glassBorderTop,
                onClick = null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = rowInteractionSource,
                            indication = null
                        ) { openKeyboard() }
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Open search keyboard",
                        tint = colors.accentPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    BasicTextField(
                        value = textFieldValue,
                        onValueChange = { newVal -> dispatchLocalQuery(newVal) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                onSubmitSearch(textFieldValue.text)
                                keyboardController?.hide()
                            }
                        ),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accentPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                            .focusRequester(searchFocusRequester)
                            .onFocusChanged { focusState ->
                                isSearchFocused = focusState.isFocused
                                if (focusState.isFocused) {
                                    showIme()
                                }
                            }
                            .testTag("search_screen_input"),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 40.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (textFieldValue.text.isEmpty()) {
                                    val hintText = when (uiState.settings.networkMode) {
                                        PlaybackNetworkMode.OFFLINE_ONLY -> "Search offline songs, artists, albums…"
                                        PlaybackNetworkMode.ONLINE_ONLY -> "Search online songs, singers, DJs…"
                                        PlaybackNetworkMode.HYBRID -> stringResource(R.string.search_tracks_hint)
                                    }
                                    Text(
                                        text = hintText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (uiState.isSearchingOnline) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(horizontal = 6.dp)
                                    .size(18.dp),
                                color = colors.accentPrimary,
                                strokeWidth = 2.dp
                            )
                        }
                        if (textFieldValue.text.isNotEmpty()) {
                            @OptIn(ExperimentalFoundationApi::class)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .combinedClickable(
                                        onClick = { performBackspaceSingle() },
                                        onLongClick = { performBackspaceLong() }
                                    )
                                    .testTag("search_backspace_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AuraIcons.Backspace,
                                    contentDescription = "Backspace character or long press to clear all",
                                    tint = colors.accentPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        } else if (!uiState.isSearchingOnline) {
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                    }
                }
            }
        }

        // Online / Offline Search & Play Mode Selector
        item(key = "search_network_mode_bar", contentType = "network_mode_bar") {
            val modes = PlaybackNetworkMode.entries
            val activeIdx = modes.indexOf(uiState.settings.networkMode).coerceAtLeast(0)
            LiquidWaterSegmentedBar(
                items = modes.map { mode ->
                    LiquidSegmentItem(
                        label = mode.label,
                        testTag = "search_mode_${mode.name.lowercase()}",
                        activeColor = when (mode) {
                            PlaybackNetworkMode.HYBRID -> colors.accentPrimary
                            PlaybackNetworkMode.ONLINE_ONLY -> colors.accentEmerald
                            PlaybackNetworkMode.OFFLINE_ONLY -> colors.accentAmber
                        }
                    )
                },
                selectedIndex = activeIdx,
                ecoMode = uiState.settings.ecoBatteryMode,
                onSelectIndex = { idx -> onSelectNetworkMode(modes[idx]) },
                height = 48.dp,
                outerCornerRadius = 24.dp,
                textStyle = MaterialTheme.typography.labelMedium
            )
        }

        // Quick Search Suggestion Pills
        if (uiState.settings.networkMode != PlaybackNetworkMode.OFFLINE_ONLY) {
            item(key = "quick_search_pills", contentType = "quick_pills") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(QUICK_SEARCH_TAGS, key = { it }, contentType = { "quick_tag" }) { tag ->
                        val selected = uiState.searchQuery.equals(tag, ignoreCase = true)
                        GlassPanel(
                            shape = RoundedCornerShape(18.dp),
                            tintColor = if (selected) colors.accentPrimary.copy(alpha = 0.22f) else colors.glassSubtle,
                            accentBorder = if (selected) colors.accentPrimary else null,
                            onClick = {
                                dispatchLocalQuery(TextFieldValue(tag, TextRange(tag.length)))
                            },
                            modifier = Modifier.testTag("quick_search_${tag.lowercase().replace(" ", "_")}")
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.accentPrimary else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        if (uiState.searchQuery.isBlank() && uiState.settings.networkMode == PlaybackNetworkMode.OFFLINE_ONLY) {
            item(key = "offline_search_all_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "All Offline Songs (${tracks.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    if (tracks.isNotEmpty()) {
                        Text(
                            text = "Play All",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentAmber,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onPlayTracks(tracks, 0, null, "Offline Songs") }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("search_offline_play_all")
                        )
                    }
                }
            }
            if (tracks.isEmpty()) {
                item(key = "offline_search_empty", contentType = "empty_state") {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        tintColor = colors.glassSubtle
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AuraIcons.OfflinePin,
                                contentDescription = null,
                                tint = colors.accentAmber,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "No offline songs saved yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Download songs or switch above to Online + Offline to stream.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = tracks,
                    key = { _, t -> "srch_off_${t.id}" },
                    contentType = { _, _ -> "track_row" }
                ) { index, track ->
                    val isActive = uiState.playback.currentTrack?.id == track.id
                    GlassTrackRow(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && uiState.playback.showPauseButton,
                        ecoMode = uiState.settings.ecoBatteryMode,
                        downloadProgress = uiState.downloadProgress[track.id],
                        onPlayClick = { onPlayTracks(tracks, index, null, "Offline Songs") },
                        onDownloadClick = { onDownloadTrack(track) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                        onToggleFavoriteClick = { onToggleFavorite(track) },
                        activeDurationMs = uiState.playback.durationMs
                    )
                }
            }
        } else if (uiState.searchQuery.isBlank()) {
            // Compact Circular Top Singers & Artists Profile Strip
            item(key = "search_top_singers_header", contentType = "section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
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
                                imageVector = AuraIcons.ArtistMic,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = if (uiState.selectedSingerGroup == SingerGroup.LOFI) {
                                "Lo-Fi • All Singers"
                            } else {
                                "Top Singers & Artists"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlassPanel(
                        shape = CircleShape,
                        tintColor = colors.glassMedium
                    ) {
                        Text(
                            text = "${uiState.featuredSingersForGroup.size} artists",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accentPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            item(key = "search_singer_group_filters", contentType = "singer_groups") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(SingerGroup.entries, key = { it.name }, contentType = { "singer_group_chip" }) { group ->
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
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) colors.accentEmerald else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            item(key = "search_all_singers_carousel", contentType = "artists_row") {
                val openInLofiMode = uiState.selectedSingerGroup == SingerGroup.LOFI
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(
                        items = uiState.featuredSingersForGroup,
                        key = { "srch_hub_${it.id}" },
                        contentType = { "artist_avatar" }
                    ) { artist ->
                        ArtistAvatarCard(
                            artist = artist,
                            onClick = { onOpenArtist(artist, openInLofiMode) }
                        )
                    }
                }
            }

            // Search History Section
            if (searchHistory.isNotEmpty()) {
                item(key = "search_history_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AuraIcons.History,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Search History",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                        }
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onClearSearchHistory)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("clear_search_history_button")
                        )
                    }
                }
                item(key = "search_history_chips") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(searchHistory, key = { "hist_${it.query}" }) { entry ->
                            GlassPanel(
                                shape = RoundedCornerShape(18.dp),
                                tintColor = colors.glassMedium,
                                accentBorder = colors.accentPrimary.copy(alpha = 0.4f),
                                onClick = {
                                    lastLocalEditMs = System.currentTimeMillis()
                                    lastDispatchedQuery = entry.query
                                    textFieldValue = TextFieldValue(entry.query, TextRange(entry.query.length))
                                    onSubmitSearch(entry.query)
                                    keyboardController?.hide()
                                },
                                modifier = Modifier.testTag("search_history_chip_${entry.query}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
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
                                        text = entry.query,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove ${entry.query} from search history",
                                        tint = colors.textMuted,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .clickable { onDeleteSearchHistory(entry.query) }
                                            .padding(3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recently Played History Section
            item(key = "recent_play_history_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AuraIcons.History,
                            contentDescription = null,
                            tint = colors.accentEmerald,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = if (recentlyPlayed.isNotEmpty()) {
                                "Recently Played (${recentlyPlayed.size})"
                            } else {
                                "Recently Played"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                    }
                    if (recentlyPlayed.isNotEmpty()) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onClearPlayHistory)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("search_clear_recent_play_button")
                        )
                    }
                }
            }

            if (recentlyPlayed.isEmpty()) {
                item(key = "recent_play_empty", contentType = "empty_state") {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        tintColor = colors.glassSubtle
                    ) {
                        Text(
                            text = "Songs you play will appear here for instant replay.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                }
            } else {
                val recentList = recentlyPlayed.take(15)
                itemsIndexed(
                    items = recentList,
                    key = { _, t -> "recent_played_${t.id}" },
                    contentType = { _, _ -> "track_row" }
                ) { index, track ->
                    val isActive = uiState.playback.currentTrack?.id == track.id
                    GlassTrackRow(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && uiState.playback.showPauseButton,
                        ecoMode = uiState.settings.ecoBatteryMode,
                        downloadProgress = uiState.downloadProgress[track.id],
                        onPlayClick = { onPlayTracks(recentList, index, null, "Recently Played") },
                        onDownloadClick = { onDownloadTrack(track) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                        onToggleFavoriteClick = { onToggleFavorite(track) },
                        activeDurationMs = uiState.playback.durationMs
                    )
                }
            }
        } else {
            // Matching Singers / Artists Section
            if (matchedArtists.isNotEmpty()) {
                item(key = "search_artists_header") {
                    Text(
                        text = "Singers & Artists (${matchedArtists.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
                item(key = "search_artists_row") {
                    val isLofiQuery = uiState.searchQuery.contains("lofi", ignoreCase = true) ||
                        uiState.searchQuery.contains("lo-fi", ignoreCase = true)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(matchedArtists, key = { "match_art_${it.id}" }) { artist ->
                            ArtistAvatarCard(
                                artist = artist,
                                onClick = { onOpenArtist(artist, isLofiQuery) }
                            )
                        }
                    }
                }
            }

            // Matching Albums Section
            if (albums.isNotEmpty()) {
                item(key = "search_albums_header") {
                    Text(
                        text = "Matching Albums (${albums.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
                item(key = "search_albums_row") {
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

            // Matching Tracks Section
            item(key = "search_tracks_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Full Songs (${tracks.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    if (tracks.isNotEmpty()) {
                        val totalMs = tracks.sumOf { it.durationMs }
                        Text(
                            text = "Total ${formatAlbumDuration(totalMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentPrimary
                        )
                    }
                }
            }

            if (tracks.isEmpty() && !uiState.isSearchingOnline) {
                item(key = "search_empty", contentType = "empty_state") {
                    GlassPanel(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        tintColor = colors.glassSubtle
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "No matching tracks for \"${uiState.searchQuery}\"",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Try searching an artist name, Hindi, Hip-Hop, or Bhojpuri hit.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = tracks,
                    key = { _, t -> "srch_${t.id}" },
                    contentType = { _, _ -> "track_row" }
                ) { index, track ->
                    val isActive = uiState.playback.currentTrack?.id == track.id
                    GlassTrackRow(
                        track = track,
                        isActive = isActive,
                        isPlaying = isActive && uiState.playback.showPauseButton,
                        ecoMode = uiState.settings.ecoBatteryMode,
                        downloadProgress = uiState.downloadProgress[track.id],
                        onPlayClick = { onPlayTracks(tracks, index, null, "Search: ${uiState.searchQuery}") },
                        onDownloadClick = { onDownloadTrack(track) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                        onToggleFavoriteClick = { onToggleFavorite(track) },
                        activeDurationMs = uiState.playback.durationMs
                    )
                }
            }
        }
    }
}

@Composable
fun GlassAlbumCard(
    album: MusicAlbum,
    onOpenAlbum: () -> Unit,
    onPlayAlbum: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    GlassPanel(
        modifier = modifier
            .width(174.dp)
            .testTag("album_card_${album.id}"),
        shape = RoundedCornerShape(26.dp),
        tintColor = colors.glassMedium,
        borderWidth = 1.1.dp,
        accentBorder = colors.accentPrimary.copy(alpha = 0.48f),
        elevationShadow = if (colors.isDark) 12.dp else 7.dp,
        onClick = onOpenAlbum
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        width = 0.85.dp,
                        color = if (colors.isDark) colors.accentPrimary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) {
                TrackArtwork(
                    artworkUrl = album.artworkUrl,
                    localKey = album.localArtworkKey,
                    contentDescription = "${album.title} album art",
                    modifier = Modifier.matchParentSize()
                )
                // Subtle glass reflection scrim so badges & droplet gleam over any artwork
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.14f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.44f)
                                )
                            )
                        )
                )
                // Frosted Liquid Album Duration Capsule
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(colors.elevated.copy(alpha = 0.88f))
                        .border(
                            width = 0.75.dp,
                            color = if (colors.isDark) colors.accentPrimary.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.55f),
                            shape = CircleShape
                        )
                        .padding(horizontal = 8.dp, vertical = 3.5.dp)
                ) {
                    Text(
                        text = formatTimeMs(album.resolvedTotalDurationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentPrimary
                    )
                }
                // Direct Play Album Floating Liquid Droplet Button
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = colors.accentPrimary.copy(alpha = 0.45f)
                        )
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(colors.accentPrimary, colors.accentEmerald)))
                        .border(
                            width = 1.dp,
                            color = if (colors.isDark) colors.accentPrimary.copy(alpha = 0.48f) else Color.White.copy(alpha = 0.65f),
                            shape = CircleShape
                        )
                        .clickable(onClick = onPlayAlbum)
                        .testTag("album_play_btn_${album.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AuraIcons.Play,
                        contentDescription = "Play ${album.title}",
                        tint = colors.onAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = album.artist,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${album.resolvedTrackCount} songs • ${formatAlbumDuration(album.resolvedTotalDurationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.accentPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
