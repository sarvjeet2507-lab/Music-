package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.TrackEntity
import com.example.ui.components.GlassPanel
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.theme.auraPaletteForKey

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, accentKey: String) -> Unit
) {
    val colors = AuraGlassTheme.colors
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedAccent by remember { mutableStateOf("aurora") }
    val accents = listOf("aurora" to "Aurora", "solstice" to "Solstice", "velvet" to "Velvet", "horizon" to "Horizon")

    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            shape = RoundedCornerShape(28.dp),
            tintColor = colors.elevated.copy(alpha = 0.96f),
            accentBorder = colors.accentPrimary.copy(alpha = 0.6f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Create Glass Playlist",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    colors = glassTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playlist_name_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Vibe or mood (optional)") },
                    singleLine = true,
                    colors = glassTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Aura Glass Theme",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    accents.forEach { (key, label) ->
                        val palette = auraPaletteForKey(key, isDark = true)
                        val isSelected = selectedAccent == key
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(palette.primaryGlow.copy(0.75f), palette.secondaryGlow.copy(0.65f))
                                    )
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) colors.textPrimary else colors.glassBorderTop,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedAccent = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = colors.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onCreate(name, description, selectedAccent)
                                onDismiss()
                            }
                        },
                        enabled = name.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentPrimary,
                            contentColor = colors.onAccent
                        ),
                        modifier = Modifier.testTag("confirm_create_playlist_button")
                    ) {
                        Text("Create")
                    }
                }
            }
        }
    }
}

@Composable
fun AddToPlaylistDialog(
    track: TrackEntity,
    playlists: List<PlaylistWithTracks>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Long, String) -> Unit,
    onCreateNewPlaylistClick: () -> Unit
) {
    val colors = AuraGlassTheme.colors

    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            shape = RoundedCornerShape(28.dp),
            tintColor = colors.elevated.copy(alpha = 0.96f),
            accentBorder = colors.accentPrimary.copy(alpha = 0.55f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Add to Playlist",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )
                Text(
                    text = "${track.title} • ${track.artist}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 1
                )

                if (playlists.isEmpty()) {
                    Text(
                        text = "No playlists yet. Create one to start curating.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((playlists.size.coerceAtMost(4) * 62).dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(playlists, key = { it.playlist.id }) { item ->
                            val palette = auraPaletteForKey(item.playlist.accentKey, isDark = colors.isDark)
                            GlassPanel(
                                shape = RoundedCornerShape(16.dp),
                                tintColor = colors.glassMedium,
                                onClick = {
                                    onSelectPlaylist(item.playlist.id, item.playlist.name)
                                    onDismiss()
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(palette.primaryGlow, palette.secondaryGlow)
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = AuraIcons.MusicNote,
                                            contentDescription = null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.playlist.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "${item.tracks.size} tracks",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        onDismiss()
                        onCreateNewPlaylistClick()
                    }) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = colors.accentPrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Playlist", color = colors.accentPrimary)
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun AddAudioSourceDialog(
    onDismiss: () -> Unit,
    onImportLocalAudio: () -> Unit,
    onAddStreamUrl: (title: String, artist: String, url: String) -> Unit
) {
    val colors = AuraGlassTheme.colors
    var showUrlForm by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }

    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            shape = RoundedCornerShape(28.dp),
            tintColor = colors.elevated.copy(alpha = 0.96f),
            accentBorder = colors.accentPrimary.copy(alpha = 0.6f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (showUrlForm) "Add HTTPS Audio Stream" else "Add Audio to AuraPlay",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.textPrimary
                )

                if (!showUrlForm) {
                    GlassPanel(
                        shape = RoundedCornerShape(18.dp),
                        tintColor = colors.glassMedium,
                        accentBorder = colors.accentEmerald,
                        onClick = {
                            onDismiss()
                            onImportLocalAudio()
                        },
                        modifier = Modifier.testTag("import_device_audio_option")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AuraIcons.FolderAudio,
                                contentDescription = null,
                                tint = colors.accentEmerald,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "Import Local Audio File",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "MP3, M4A, FLAC, WAV from phone for offline playback",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    GlassPanel(
                        shape = RoundedCornerShape(18.dp),
                        tintColor = colors.glassMedium,
                        accentBorder = colors.accentPrimary,
                        onClick = { showUrlForm = true },
                        modifier = Modifier.testTag("add_custom_stream_option")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AuraIcons.LinkStream,
                                contentDescription = null,
                                tint = colors.accentPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "Add Direct Stream URL",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Stream or download any HTTPS audio track link",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onDismiss) {
                            Text("Close", color = colors.textSecondary)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Track title") },
                        singleLine = true,
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = artist,
                        onValueChange = { artist = it },
                        label = { Text("Artist") },
                        singleLine = true,
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("Direct HTTPS audio URL") },
                        singleLine = true,
                        colors = glassTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showUrlForm = false }) {
                            Text("Back", color = colors.textSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onAddStreamUrl(title, artist, url)
                                onDismiss()
                            },
                            enabled = url.startsWith("https://") && url.length > 10,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accentPrimary,
                                contentColor = colors.onAccent
                            )
                        ) {
                            Text("Stream Now")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun glassTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = AuraGlassTheme.colors.textPrimary,
    unfocusedTextColor = AuraGlassTheme.colors.textPrimary,
    focusedBorderColor = AuraGlassTheme.colors.accentPrimary,
    unfocusedBorderColor = AuraGlassTheme.colors.textMuted.copy(alpha = 0.45f),
    focusedLabelColor = AuraGlassTheme.colors.accentPrimary,
    unfocusedLabelColor = AuraGlassTheme.colors.textSecondary,
    cursorColor = AuraGlassTheme.colors.accentCoral
)
