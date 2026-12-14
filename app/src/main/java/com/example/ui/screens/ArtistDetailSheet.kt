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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    GlassPanel(
        modifier = modifier
            .width(110.dp)
            .testTag("artist_card_${artist.id}"),
        shape = RoundedCornerShape(24.dp),
        tintColor = colors.glassMedium,
        borderWidth = 1.05.dp,
        accentBorder = colors.accentPrimary.copy(alpha = 0.44f),
        elevationShadow = if (colors.isDark) 10.dp else 6.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 9.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = colors.accentPrimary.copy(alpha = 0.35f)
                    )
                    .clip(CircleShape)
                    .border(
                        width = 1.75.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.85f),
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
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accentPrimary.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = artist.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accentPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun ArtistDetailOverlay(
    artist: MusicArtist,
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onDismiss: () -> Unit,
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
    val sessionLabel = if (lofiOnly) "${artist.name} • Lo-Fi" else artist.name

    BackHandler(onBack = onDismiss)

    Box(modifier = Modifier.fillMaxSize()) {
        DynamicAuraBackground(
            artworkKey = artist.localArtworkKey,
            artworkUrl = artist.imageUrl,
            dynamicBlurEnabled = uiState.settings.dynamicBlurEnabled,
            ecoMode = uiState.settings.ecoBatteryMode,
            isPlaying = uiState.playback.isPlaying
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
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
                                imageVector = AuraIcons.ArtistMic,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (lofiOnly) "SINGER • LO-FI MODE" else "SINGER CATALOG",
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
                                    text = "${artist.tracks.size} hits • ${artist.lofiTracks.size} Lo-Fi mixes",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accentEmerald
                                )
                            }
                        }

                        // All Songs vs Lo-Fi Songs Pill Switcher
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
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(vertical = 10.dp)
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
                                    text = "Lo-Fi Songs (${artist.lofiTracks.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (lofiOnly) colors.accentEmerald else colors.textSecondary,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(vertical = 10.dp)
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
                    Text(
                        text = if (lofiOnly) "${artist.name} — Lo-Fi & Slowed" else "Popular Songs",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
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
                                    "No Lo-Fi versions found for ${artist.name} right now. Switch to All Songs or try Lo-Fi Warm sound quality in Settings!"
                                } else {
                                    "No songs loaded yet for ${artist.name}. Check your internet connection."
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
                }
            }
        }
    }
}
