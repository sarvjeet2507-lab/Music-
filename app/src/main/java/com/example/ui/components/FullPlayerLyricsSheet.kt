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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontFamily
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
 * Dedicated Theme-Adaptive Lyrics Screen that opens on one tap from the song player,
 * featuring live karaoke synchronization and an 8-language switcher.
 * Uses default system font (FontFamily.Default) and honors the app's Theme Settings (Dark/Light/System).
 * Tapping outside, clicking close, or drag handle dismisses it with one tap back to player.
 */
@Composable
fun FullPlayer50PercentLyricsSheet(
    track: TrackEntity,
    lyrics: SongLyrics?,
    selectedLanguage: LyricLanguage,
    isTranslating: Boolean = false,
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
        if (lines.isEmpty()) -1
        else lines.indexOfLast { it.timeMs <= currentPositionMs }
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

    val isDark = colors.isDark

    val containerBackground = if (isDark) Color(0xFF0F172A) else Color.White
    val containerBorder = remember(isDark) {
        Brush.linearGradient(
            if (isDark) {
                listOf(
                    Color(0xFF334155),
                    Color(0xFF1E293B),
                    Color(0xFF475569)
                )
            } else {
                listOf(
                    Color(0xFFE2E8F0),
                    Color.White.copy(alpha = 0.9f),
                    Color(0xFFCBD5E1)
                )
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.5f)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .shadow(
                elevation = 24.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = if (isDark) Color(0x60000000) else Color(0x35000000),
                spotColor = if (isDark) Color(0x50000000) else Color(0x25000000)
            )
            .clip(RoundedCornerShape(28.dp))
            .background(containerBackground)
            .border(
                width = 1.2.dp,
                brush = containerBorder,
                shape = RoundedCornerShape(28.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("full_player_lyrics_sheet")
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
                    .background(if (isDark) Color(0xFF64748B) else Color(0xFF94A3B8))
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
                                text = "LIVE LYRICS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Default,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.3.sp
                                ),
                                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9))
                                    .border(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = selectedLanguage.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Default,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                                )
                            }
                        }
                        Text(
                            text = "${track.title} • ${track.artist}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Default,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                            .background(if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9))
                            .border(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1), CircleShape)
                            .testTag("lyrics_sheet_copy_button")
                    ) {
                        Icon(
                            imageVector = AuraIcons.Copy,
                            contentDescription = "Copy lyrics",
                            tint = if (isDark) Color(0xFFF1F5F9) else Color(0xFF1E293B),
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
                            .background(if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9))
                            .border(1.dp, if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1), CircleShape)
                            .testTag("lyrics_sheet_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close lyrics screen",
                            tint = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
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
                            colors.accentPrimary.copy(alpha = if (isDark) 0.22f else 0.15f)
                        } else {
                            if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)
                        },
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        label = "langChipBg_${lang.code}"
                    )
                    val chipBorderColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            colors.accentPrimary
                        } else {
                            if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)
                        },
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
                                width = if (isSelected) 1.5.dp else 1.dp,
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
                                    fontFamily = FontFamily.Default,
                                    fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold
                                ),
                                color = if (isSelected) colors.accentPrimary else (if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A))
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Lyrics Lines Body with real-time scrolling and karaoke highlight
            val waitingForTranslation = isTranslating &&
                selectedLanguage != LyricLanguage.ORIGINAL &&
                lyrics?.linesByLanguage?.get(selectedLanguage).isNullOrEmpty()

            if (lines.isEmpty() || waitingForTranslation) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            color = colors.accentPrimary,
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = if (waitingForTranslation) {
                                "Translating lyrics to ${selectedLanguage.label}…"
                            } else {
                                "Loading original lyrics for ${track.title}…"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = FontFamily.Default,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = scrollState,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isDark) Color(0xFF020617) else Color(0xFFF8FAFC))
                        .border(1.dp, if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0), RoundedCornerShape(18.dp))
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
                                    if (isActive) colors.accentPrimary.copy(alpha = if (isDark) 0.22f else 0.16f)
                                    else Color.Transparent
                                )
                                .then(
                                    if (isActive) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = colors.accentPrimary,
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
                                        fontFamily = FontFamily.Default,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 18.sp
                                    )
                                } else {
                                    MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = FontFamily.Default,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                },
                                color = if (isActive) {
                                    colors.accentPrimary
                                } else if (index < activeLineIndex) {
                                    if (isDark) Color(0xFF64748B) else Color(0xFF64748B)
                                } else {
                                    if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
