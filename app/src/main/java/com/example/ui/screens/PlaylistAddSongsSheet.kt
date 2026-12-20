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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.TrackEntity
import com.example.ui.components.GlassPanel
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import java.text.BreakIterator
import kotlinx.coroutines.delay

/**
 * Multi-select crystal-glass dialog for selecting and adding one or multiple songs
 * (from Home, Library, Offline Vault, Recently Played, or live Online Search) into a playlist.
 */
@Composable
fun PlaylistAddSongsDialog(
    playlistName: String,
    existingTrackIds: Set<String>,
    candidateTracks: List<TrackEntity>,
    isOnlineAvailable: Boolean,
    onSearchOnline: suspend (String) -> List<TrackEntity>,
    onConfirmAdd: (List<TrackEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AuraGlassTheme.colors
    var textFieldValue by remember { mutableStateOf(TextFieldValue("")) }
    val query = textFieldValue.text
    var isSearchFocused by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    var onlineMatches by remember { mutableStateOf<List<TrackEntity>>(emptyList()) }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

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
            textFieldValue = TextFieldValue(
                text = newText,
                selection = TextRange(newCursorPos.coerceIn(0, newText.length))
            )
        }
        openKeyboard()
    }

    val performBackspaceLong: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        textFieldValue = TextFieldValue("", TextRange.Zero)
        openKeyboard()
    }

    LaunchedEffect(query, isOnlineAvailable) {
        val trimmed = query.trim()
        if (trimmed.length < 2 || !isOnlineAvailable) {
            onlineMatches = emptyList()
            isSearchingOnline = false
            return@LaunchedEffect
        }
        delay(320L)
        isSearchingOnline = true
        onlineMatches = runCatching { onSearchOnline(trimmed) }.getOrDefault(emptyList())
        isSearchingOnline = false
    }

    val allAvailablePool = remember(candidateTracks, onlineMatches, existingTrackIds) {
        (onlineMatches + candidateTracks)
            .distinctBy { it.id }
            .filter { it.id !in existingTrackIds }
    }

    val filteredTracks = remember(allAvailablePool, query) {
        val q = query.trim()
        if (q.isEmpty()) {
            allAvailablePool
        } else {
            allAvailablePool.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
        }
    }

    val selectedTracks = remember(allAvailablePool, selectedIds) {
        allAvailablePool.filter { it.id in selectedIds }
    }

    val allVisibleSelected = filteredTracks.isNotEmpty() && filteredTracks.all { it.id in selectedIds }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassPanel(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.84f)
                .testTag("playlist_add_songs_dialog"),
            shape = RoundedCornerShape(28.dp),
            tintColor = if (colors.isDark) Color(0xF00B0E14) else colors.elevated.copy(alpha = 0.96f),
            accentBorder = colors.accentEmerald.copy(alpha = 0.55f),
            borderWidth = 1.2.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add Songs",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Select songs for \"$playlistName\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_add_songs_dialog_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close add songs dialog",
                            tint = colors.textSecondary
                        )
                    }
                }

                // Search Box
                val searchRowInteraction = remember { MutableInteractionSource() }
                GlassPanel(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    tintColor = colors.glassMedium,
                    accentBorder = if (isSearchFocused || query.isNotBlank()) colors.accentPrimary else colors.accentPrimary.copy(alpha = 0.40f),
                    onClick = null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = searchRowInteraction,
                                indication = null
                            ) { openKeyboard() }
                            .padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Open search keyboard",
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        BasicTextField(
                            value = textFieldValue,
                            onValueChange = { textFieldValue = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accentPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .focusRequester(searchFocusRequester)
                                .onFocusChanged { focusState ->
                                    isSearchFocused = focusState.isFocused
                                    if (focusState.isFocused) {
                                        showIme()
                                    }
                                }
                                .testTag("playlist_add_songs_search_input"),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 44.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (query.isEmpty()) {
                                        Text(
                                            text = "Search songs or singers to add…",
                                            style = MaterialTheme.typography.bodyMedium,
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
                            if (isSearchingOnline) {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp)
                                        .size(16.dp),
                                    color = colors.accentPrimary,
                                    strokeWidth = 2.dp
                                )
                            }
                            if (query.isNotEmpty()) {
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
                                        .testTag("playlist_add_songs_backspace_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = AuraIcons.Backspace,
                                        contentDescription = "Backspace character or long press to clear all",
                                        tint = colors.accentPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else if (!isSearchingOnline) {
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                        }
                    }
                }

                // Select All + Count Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedIds.isEmpty()) {
                            "${filteredTracks.size} songs available"
                        } else {
                            "${selectedIds.size} selected"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selectedIds.isNotEmpty()) colors.accentEmerald else colors.textSecondary
                    )

                    if (filteredTracks.isNotEmpty()) {
                        GlassPanel(
                            modifier = Modifier.testTag("add_songs_select_all_button"),
                            shape = CircleShape,
                            tintColor = colors.glassMedium,
                            accentBorder = colors.accentEmerald.copy(alpha = 0.50f),
                            onClick = {
                                selectedIds = if (allVisibleSelected) {
                                    selectedIds - filteredTracks.map { it.id }.toSet()
                                } else {
                                    selectedIds + filteredTracks.map { it.id }
                                }
                            }
                        ) {
                            Text(
                                text = if (allVisibleSelected) "Deselect All" else "Select All",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentEmerald,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Selectable Song List
                if (filteredTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isSearchingOnline) {
                                "Searching songs…"
                            } else if (query.isNotBlank()) {
                                "No matching songs found for \"$query\""
                            } else {
                                "All loaded songs are already in this playlist. Search above to find more!"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredTracks, key = { "add_pick_${it.id}" }) { track ->
                            val isSelected = track.id in selectedIds
                            SelectablePlaylistTrackRow(
                                track = track,
                                isSelected = isSelected,
                                accentColor = colors.accentEmerald,
                                onToggleSelect = {
                                    selectedIds = if (isSelected) {
                                        selectedIds - track.id
                                    } else {
                                        selectedIds + track.id
                                    }
                                },
                                modifier = Modifier.testTag("add_song_pick_row_${track.id}")
                            )
                        }
                    }
                }

                // Bottom Confirm Add Button
                val canAdd = selectedTracks.isNotEmpty()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            if (canAdd) {
                                Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                            } else {
                                Brush.horizontalGradient(listOf(colors.glassSubtle, colors.glassSubtle))
                            }
                        )
                        .clickable(enabled = canAdd) {
                            onConfirmAdd(selectedTracks)
                            onDismiss()
                        }
                        .padding(vertical = 13.dp)
                        .testTag("confirm_add_songs_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            tint = if (canAdd) colors.onAccent else colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (canAdd) {
                                "Add ${selectedTracks.size} Song${if (selectedTracks.size == 1) "" else "s"}"
                            } else {
                                "Select Songs to Add"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (canAdd) colors.onAccent else colors.textMuted
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reusable crystal-glass selectable song row used both for Add Songs picker
 * and Playlist Multi-Select Delete mode.
 */
@Composable
fun SelectablePlaylistTrackRow(
    track: TrackEntity,
    isSelected: Boolean,
    accentColor: Color,
    onToggleSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    GlassPanel(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        tintColor = if (isSelected) {
            accentColor.copy(alpha = if (colors.isDark) 0.16f else 0.13f)
        } else {
            colors.glassSubtle
        },
        accentBorder = if (isSelected) accentColor.copy(alpha = 0.70f) else null,
        onClick = onToggleSelect
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular crystal checkbox
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) accentColor else Color.Transparent)
                    .border(
                        width = 1.6.dp,
                        color = if (isSelected) accentColor else colors.textMuted.copy(alpha = 0.65f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Selected",
                        tint = colors.onAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            TrackArtwork(
                artworkUrl = track.artworkUrl,
                localKey = track.localArtworkKey,
                contentDescription = track.title,
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSelected) accentColor else colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${track.artist} • ${formatShortTrackDuration(track.durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatShortTrackDuration(durationMs: Long): String {
    val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "$mins:${secs.toString().padStart(2, '0')}"
}
