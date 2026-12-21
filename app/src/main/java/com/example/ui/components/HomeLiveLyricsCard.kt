package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TrackEntity
import com.example.data.remote.LyricLanguage
import com.example.data.remote.LyricLine
import com.example.data.remote.SongLyrics
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons

/**
 * 3D Water Liquid Glass Live Lyrics panel for the Home screen.
 * Displays synchronized line-by-line karaoke lyrics with dynamic language switching
 * across all 8 supported languages (Original, Hinglish, English, Hindi, Punjabi, Bhojpuri, Spanish, French).
 */
@Composable
fun HomeLiveLyricsCard(
    currentTrack: TrackEntity,
    lyrics: SongLyrics?,
    selectedLanguage: LyricLanguage,
    isExpanded: Boolean,
    onSelectLanguage: (LyricLanguage) -> Unit,
    onToggleExpanded: () -> Unit,
    onSeekToPosition: (Long) -> Unit = {},
    isPlaying: Boolean = true,
    ecoMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val currentPositionMs = LocalPlaybackPositionMsState.current.value

    val lines: List<LyricLine> = remember(lyrics, selectedLanguage) {
        if (lyrics == null) emptyList()
        else lyrics.linesByLanguage[selectedLanguage]
            ?: lyrics.linesByLanguage[LyricLanguage.ORIGINAL]
            ?: emptyList()
    }

    val activeLineIndex = remember(lines, currentPositionMs) {
        if (lines.isEmpty()) 0
        else {
            val idx = lines.indexOfLast { it.timeMs <= currentPositionMs }
            if (idx == -1) 0 else idx
        }
    }

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val shouldAnimateWave = isPlaying && !ecoMode && lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val wavePhaseState = remember { mutableFloatStateOf(0.25f) }
    LaunchedEffect(shouldAnimateWave) {
        if (!shouldAnimateWave) return@LaunchedEffect
        var lastTick = 0L
        while (isActive) {
            withFrameNanos { nanos ->
                if (lastTick == 0L || nanos - lastTick >= 48_000_000L) {
                    val dt = if (lastTick == 0L) 0f else ((nanos - lastTick) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    wavePhaseState.floatValue = (wavePhaseState.floatValue + dt * 0.7f) % 1f
                    lastTick = nanos
                }
            }
        }
    }

    GlassPanel(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_live_lyrics_card"),
        shape = RoundedCornerShape(24.dp),
        tintColor = if (colors.isDark) Color(0xFF060913) else colors.glassStrong,
        accentBorder = colors.accentPrimary.copy(alpha = if (colors.isDark) 0.45f else 0.35f),
        elevationShadow = if (colors.isDark) 16.dp else 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Top Bar: Live Karaoke badge + Song title + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    // Animated 3-bar miniature visualizer
                    Canvas(
                        modifier = Modifier
                            .size(width = 18.dp, height = 18.dp)
                            .testTag("lyrics_live_visualizer")
                    ) {
                        val barWidth = 3.2.dp.toPx()
                        val space = 2.4.dp.toPx()
                        val wavePhase = wavePhaseState.floatValue
                        for (i in 0 until 3) {
                            val factor = kotlin.math.abs(kotlin.math.sin(wavePhase * Math.PI.toFloat() * 2f + (i * 1.3f)))
                            val barH = size.height * (0.28f + 0.68f * factor)
                            drawRoundRect(
                                color = colors.accentPrimary,
                                topLeft = Offset(i * (barWidth + space), size.height - barH),
                                size = Size(barWidth, barH),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "LIVE LYRICS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.1.sp
                                ),
                                color = colors.accentPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.accentPrimary.copy(alpha = 0.15f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = selectedLanguage.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accentPrimary
                                )
                            }
                        }
                        Text(
                            text = "${currentTrack.title} • ${currentTrack.artist}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // Copy full lyrics button
                    IconButton(
                        onClick = {
                            if (lines.isNotEmpty()) {
                                val allText = lines.joinToString("\n") { it.text }
                                clipboard.setText(AnnotatedString(allText))
                                Toast.makeText(
                                    context,
                                    "Copied ${selectedLanguage.label} lyrics to clipboard",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("lyrics_copy_button")
                    ) {
                        Icon(
                            imageVector = AuraIcons.Copy,
                            contentDescription = "Copy full lyrics",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Expand / Collapse button
                    IconButton(
                        onClick = onToggleExpanded,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("lyrics_expand_toggle")
                    ) {
                        Icon(
                            imageVector = if (isExpanded) AuraIcons.ExpandLess else AuraIcons.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse lyrics" else "Expand lyrics",
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Multi-Language Pill Selector (All 8 Languages)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lyrics_language_selector"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(
                    items = LyricLanguage.entries,
                    key = { it.code }
                ) { lang ->
                    val isSelected = lang == selectedLanguage
                    val chipBgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            colors.accentPrimary.copy(alpha = if (colors.isDark) 0.32f else 0.22f)
                        } else {
                            if (colors.isDark) Color(0x1AFFFFFF) else colors.glassMedium
                        },
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "langChipBg_${lang.code}"
                    )
                    val chipBorderColor by animateColorAsState(
                        targetValue = if (isSelected) colors.accentPrimary else colors.glassBorderBottom,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "langChipBorder_${lang.code}"
                    )

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(chipBgColor)
                            .border(
                                width = if (isSelected) 1.2.dp else 0.8.dp,
                                color = chipBorderColor,
                                shape = RoundedCornerShape(17.dp)
                            )
                            .clickable { onSelectLanguage(lang) }
                            .padding(horizontal = 12.dp)
                            .testTag("lyrics_language_chip_${lang.code}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.accentPrimary)
                                )
                            }
                            Text(
                                text = lang.nativeName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) colors.accentPrimary else colors.textSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Lyrics Lines Body
            if (lines.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading lyrics for ${currentTrack.title}…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }
            } else {
                AnimatedVisibility(
                    visible = !isExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    // Collapsed View: 3-line focused karaoke window
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (colors.isDark) Color(0x22000000) else Color(0x0C000000))
                            .clickable { onToggleExpanded() }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Previous line
                        if (activeLineIndex > 0) {
                            Text(
                                text = lines[activeLineIndex - 1].text,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Active Line (Glowing Karaoke Line)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.accentPrimary.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = lines[activeLineIndex].text,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                ),
                                color = colors.accentPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Next line
                        if (activeLineIndex + 1 < lines.size) {
                            Text(
                                text = lines[activeLineIndex + 1].text,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    // Expanded View: Full scrollable synchronized lyrics
                    val scrollState = rememberLazyListState()

                    LaunchedEffect(activeLineIndex) {
                        if (activeLineIndex >= 0 && activeLineIndex < lines.size) {
                            scrollState.animateScrollToItem(
                                index = (activeLineIndex - 2).coerceAtLeast(0)
                            )
                        }
                    }

                    LazyColumn(
                        state = scrollState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (colors.isDark) Color(0x33000000) else Color(0x0F000000))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = lines,
                            key = { index, line -> "${line.timeMs}_$index" }
                        ) { index, line ->
                            val isActive = index == activeLineIndex

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isActive) colors.accentPrimary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                                        else Color.Transparent
                                    )
                                    .clickable { onSeekToPosition(line.timeMs) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = line.text,
                                    style = if (isActive) {
                                        MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 16.5.sp
                                        )
                                    } else {
                                        MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Normal
                                        )
                                    },
                                    color = if (isActive) {
                                        colors.accentPrimary
                                    } else if (index < activeLineIndex) {
                                        colors.textMuted
                                    } else {
                                        colors.textSecondary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
