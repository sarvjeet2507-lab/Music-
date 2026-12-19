package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
 * Dedicated 50% screen height Plain White Lyrics Screen with Glass Design Features
 * that opens on one tap from the song player, featuring live karaoke synchronization
 * and an 8-language switcher.
 * Tapping outside, clicking close, or drag handle dismisses it with one tap back to player.
 */
@Composable
fun FullPlayer50PercentLyricsSheet(
    track: TrackEntity,
    lyrics: SongLyrics?,
    selectedLanguage: LyricLanguage,
    onSelectLanguage: (LyricLanguage) -> Unit,
    onSeekToPosition: (Long) -> Unit,
    onDismiss: () -> Unit,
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

    val scrollState = rememberLazyListState()

    LaunchedEffect(activeLineIndex) {
        if (activeLineIndex in lines.indices) {
            scrollState.animateScrollToItem((activeLineIndex - 2).coerceAtLeast(0))
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "lyricsWaveTransition")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.5f)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .shadow(
                elevation = 24.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color(0x35000000),
                spotColor = Color(0x25000000)
            )
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White)
            .border(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color(0xFFE2E8F0),
                        Color.White.copy(alpha = 0.9f),
                        Color(0xFFCBD5E1)
                    )
                ),
                shape = RoundedCornerShape(28.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("full_player_50_percent_lyrics_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Drag handle indicator (one tap to dismiss)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFCBD5E1))
                    .clickable(onClick = onDismiss)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Header: Live Lyrics badge + Song info + Copy & Close button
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
                    // Miniature visualizer
                    Canvas(
                        modifier = Modifier
                            .size(18.dp)
                            .testTag("lyrics_sheet_visualizer")
                    ) {
                        val barWidth = 3.2.dp.toPx()
                        val space = 2.2.dp.toPx()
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
                                text = "LIVE LYRICS (50%)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.1.sp
                                ),
                                color = Color(0xFF0F172A)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFF1F5F9))
                                    .border(0.8.dp, Color(0xFFE2E8F0), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = selectedLanguage.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF0F172A)
                                )
                            }
                        }
                        Text(
                            text = "${track.title} • ${track.artist}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Copy lyrics button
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
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF1F5F9))
                            .border(0.8.dp, Color(0xFFE2E8F0), CircleShape)
                            .testTag("lyrics_sheet_copy_button")
                    ) {
                        Icon(
                            imageVector = AuraIcons.Copy,
                            contentDescription = "Copy lyrics",
                            tint = Color(0xFF334155),
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    // One tap close button to go back
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF1F5F9))
                            .border(0.8.dp, Color(0xFFE2E8F0), CircleShape)
                            .testTag("lyrics_sheet_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close lyrics screen",
                            tint = Color(0xFF0F172A),
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Multi-Language Pill Selector (All 8 Languages)
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lyrics_sheet_language_selector"),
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
                            colors.accentPrimary.copy(alpha = 0.12f)
                        } else {
                            Color(0xFFF8FAFC)
                        },
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        label = "langChipBg_${lang.code}"
                    )
                    val chipBorderColor by animateColorAsState(
                        targetValue = if (isSelected) colors.accentPrimary else Color(0xFFE2E8F0),
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        label = "langChipBorder_${lang.code}"
                    )

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(32.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(chipBgColor)
                            .border(
                                width = if (isSelected) 1.2.dp else 0.8.dp,
                                color = chipBorderColor,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable { onSelectLanguage(lang) }
                            .padding(horizontal = 11.dp)
                            .testTag("lyrics_sheet_language_chip_${lang.code}"),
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
                                color = if (isSelected) colors.accentPrimary else Color(0xFF475569)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Lyrics Lines Body with real-time scrolling and karaoke highlight
            if (lines.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Loading lyrics for ${track.title}…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF64748B)
                    )
                }
            } else {
                LazyColumn(
                    state = scrollState,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFF8FAFC))
                        .border(1.dp, Color(0xFFEEF2F6), RoundedCornerShape(18.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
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
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isActive) colors.accentPrimary.copy(alpha = 0.12f)
                                    else Color.Transparent
                                )
                                .then(
                                    if (isActive) {
                                        Modifier.border(
                                            width = 1.dp,
                                            color = colors.accentPrimary.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    } else Modifier
                                )
                                .clickable { onSeekToPosition(line.timeMs) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = line.text,
                                style = if (isActive) {
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp
                                    )
                                } else {
                                    MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 15.sp
                                    )
                                },
                                color = if (isActive) {
                                    colors.accentPrimary
                                } else if (index < activeLineIndex) {
                                    Color(0xFF94A3B8)
                                } else {
                                    Color(0xFF1E293B)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
