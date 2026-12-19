package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrackEntity
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassTrackRow
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatAlbumDuration
import com.example.ui.components.formatBytesMb
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.viewmodel.MusicUiState

@Composable
fun OfflineVaultScreen(
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onImportLocalAudio: () -> Unit,
    onOpenAddAudioDialog: () -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?, String?) -> Unit,
    onRemoveOfflineTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val offlineTracks = uiState.offlineTracks
    val activeDownloads = uiState.activeDownloadingTracks
    val totalOfflineMs = offlineTracks.sumOf { it.durationMs }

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
        item(key = "vault_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.downloads_screen_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (offlineTracks.isNotEmpty()) {
                            "${offlineTracks.size} saved • ${formatAlbumDuration(totalOfflineMs)} • ${formatBytesMb(uiState.offlineStorageBytes)}"
                        } else {
                            "Your downloaded & imported songs for offline listening"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                Icon(
                    imageVector = AuraIcons.OfflinePin,
                    contentDescription = null,
                    tint = colors.accentEmerald,
                    modifier = Modifier.size(30.dp)
                )
            }
        }

        // Active In-Progress Downloads Section
        if (activeDownloads.isNotEmpty()) {
            item(key = "active_downloads_header", contentType = "section_header") {
                Text(
                    text = "Downloading Now (${activeDownloads.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.accentPrimary
                )
            }
            items(activeDownloads, key = { "dl_${it.first.id}" }, contentType = { "active_download" }) { (track, progress) ->
                GlassPanel(
                    shape = RoundedCornerShape(22.dp),
                    tintColor = colors.glassMedium,
                    accentBorder = colors.accentPrimary.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(
                            artworkUrl = track.artworkUrl,
                            localKey = track.localArtworkKey,
                            contentDescription = null,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = colors.accentPrimary,
                                trackColor = colors.trackInactive
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentPrimary
                        )
                    }
                }
            }
        }

        // Quick Action Bar for Download List
        item(key = "download_actions_card", contentType = "actions_card") {
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassMedium,
                accentBorder = colors.accentEmerald.copy(alpha = 0.6f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (offlineTracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald)))
                                    .clickable { onPlayTracks(offlineTracks, 0, false, "Download List") }
                                    .padding(vertical = 11.dp)
                                    .testTag("downloads_play_all_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(AuraIcons.Play, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(17.dp))
                                    Text("Play All", style = MaterialTheme.typography.labelLarge, color = colors.onAccent)
                                }
                            }
                            GlassPanel(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                tintColor = colors.glassStrong,
                                onClick = { onPlayTracks(offlineTracks, 0, true, "Download List") }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 11.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(AuraIcons.Shuffle, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("vault_import_local_button"),
                            shape = RoundedCornerShape(16.dp),
                            tintColor = colors.accentEmerald.copy(alpha = 0.16f),
                            accentBorder = colors.accentEmerald.copy(alpha = 0.65f),
                            onClick = onImportLocalAudio
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = AuraIcons.FolderAudio,
                                    contentDescription = null,
                                    tint = colors.accentEmerald,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Import Audio",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accentEmerald
                                )
                            }
                        }

                        GlassPanel(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            tintColor = colors.glassStrong,
                            onClick = onOpenAddAudioDialog
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = AuraIcons.LinkStream,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Add URL",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Downloaded & Local Tracks List
        item(key = "offline_list_header", contentType = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Saved Songs (${offlineTracks.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                if (totalOfflineMs > 0L) {
                    Text(
                        text = formatTimeMs(totalOfflineMs),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentEmerald
                    )
                }
            }
        }

        if (offlineTracks.isEmpty()) {
            item(key = "offline_empty", contentType = "empty_state") {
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
                            imageVector = AuraIcons.Download,
                            contentDescription = null,
                            tint = colors.accentEmerald,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = stringResource(R.string.empty_offline_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.empty_offline_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        } else {
            itemsIndexed(
                items = offlineTracks,
                key = { _, t -> t.id },
                contentType = { _, _ -> "track_row" }
            ) { index, track ->
                val isActive = uiState.playback.currentTrack?.id == track.id
                GlassTrackRow(
                    track = track,
                    isActive = isActive,
                    isPlaying = isActive && uiState.playback.showPauseButton,
                    ecoMode = uiState.settings.ecoBatteryMode,
                    downloadProgress = null,
                    activeDurationMs = uiState.playback.durationMs,
                    onPlayClick = { onPlayTracks(offlineTracks, index, null, "Download List") },
                    onDownloadClick = {},
                    onAddToPlaylistClick = {},
                    onToggleFavoriteClick = { onToggleFavorite(track) },
                    onRemoveClick = { onRemoveOfflineTrack(track) }
                )
            }
        }
    }
}
