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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import com.example.data.remote.MusicAlbum
import com.example.data.remote.MusicArtist
import com.example.data.remote.MusicCategory
import com.example.data.remote.SingerGroup
import com.example.data.remote.SongEra
import com.example.ui.components.GlassPanel
import com.example.ui.components.GlassTrackRow
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatAlbumDuration
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.viewmodel.MusicUiState

private val SUGGESTION_VIBES = listOf(
    "All Mix", "New Hindi", "Old Hindi", "Bhojpuri", "Punjabi", "Haryanvi",
    "Bollywood", "South", "Superhit BGM", "Lo-Fi", "Phonk", "Hip-Hop"
)

@Composable
fun DiscoverScreen(
    uiState: MusicUiState,
    bottomInsetPadding: Dp,
    onOpenSearchTab: () -> Unit,
    onSelectCategory: (MusicCategory) -> Unit,
    onSelectEra: (SongEra) -> Unit,
    onSelectSingerGroup: (SingerGroup) -> Unit,
    onOpenArtist: (MusicArtist, Boolean) -> Unit,
    onConnectSpotify: () -> Unit,
    onSuggestNewMusic: (String) -> Unit,
    onOpenAlbum: (MusicAlbum) -> Unit,
    onPlayAlbum: (MusicAlbum) -> Unit,
    onPlayTracks: (List<TrackEntity>, Int, Boolean?, String?) -> Unit,
    onDownloadTrack: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddToPlaylistClick: (TrackEntity) -> Unit,
    onClearPlayHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AuraGlassTheme.colors
    val tracks = uiState.displayedHomeTracks
    val albums = uiState.displayedCatalogAlbums
    val suggested = uiState.displayedSuggestedTracks
    val recentPlayed = uiState.recentlyPlayedTracks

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
        // Clean Minimal Liquid Glass Header (Refresh, Theme, Battery & Add Audio live in Settings)
        item(key = "header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                    StatusGlassBadge(
                        isOnline = uiState.isOnline && !uiState.settings.offlineOnlyMode,
                        offlineOnly = uiState.settings.offlineOnlyMode
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (uiState.settings.offlineOnlyMode) {
                        "Download List active • Zero data streaming"
                    } else {
                        "Old & New Hindi, Bhojpuri, Punjabi, Haryanvi & Full Songs"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

        // Quick Liquid Glass Search Shortcut Pill
        item(key = "home_search_shortcut") {
            GlassPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("home_search_shortcut"),
                shape = RoundedCornerShape(25.dp),
                tintColor = colors.glassMedium,
                onClick = onOpenSearchTab
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Open Search",
                        tint = colors.accentPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Search Old/New Hindi, Bhojpuri, Punjabi, Haryanvi, BGM…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Category Filter Chips (Hindi, Old Hindi, Bhojpuri, Punjabi, Haryanvi, Bollywood, South, Superhit BGM, Lo-Fi...)
        item(key = "categories") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MusicCategory.entries, key = { it.name }) { category ->
                    val selected = uiState.selectedCategory == category
                    GlassPanel(
                        shape = RoundedCornerShape(18.dp),
                        tintColor = if (selected) colors.accentPrimary.copy(alpha = 0.22f) else colors.glassSubtle,
                        accentBorder = if (selected) colors.accentPrimary else null,
                        onClick = { onSelectCategory(category) },
                        modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                    ) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.accentPrimary else colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // Old & New Era Filter Switcher for Hindi, Bhojpuri, Punjabi, Haryanvi, Bollywood & South
        if (uiState.selectedCategory.supportsEraFilter && !uiState.settings.offlineOnlyMode) {
            item(key = "song_era_filter") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SongEra.entries.forEach { era ->
                        val selected = uiState.selectedEra == era
                        val chipLabel = when (era) {
                            SongEra.ALL -> "All ${uiState.selectedCategory.label}"
                            SongEra.NEW -> "New ${uiState.selectedCategory.label}"
                            SongEra.OLD -> "Old ${uiState.selectedCategory.label}"
                        }
                        GlassPanel(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("era_chip_${era.name.lowercase()}"),
                            shape = RoundedCornerShape(16.dp),
                            tintColor = if (selected) colors.accentEmerald.copy(alpha = 0.22f) else colors.glassSubtle,
                            accentBorder = if (selected) colors.accentEmerald else null,
                            onClick = { onSelectEra(era) }
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.accentEmerald else colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 8.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }

        // All Singers & Lo-Fi Artists Hub
        if (!uiState.settings.offlineOnlyMode) {
            item(key = "all_singers_header") {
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
                            imageVector = AuraIcons.ArtistMic,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (uiState.selectedSingerGroup == SingerGroup.LOFI) {
                                "Lo-Fi • All Singers"
                            } else {
                                "Top Singers & Artists"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = "${uiState.featuredSingersForGroup.size} singers",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentPrimary
                    )
                }
            }

            item(key = "singer_group_filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(SingerGroup.entries, key = { it.name }) { group ->
                        val selected = uiState.selectedSingerGroup == group
                        GlassPanel(
                            shape = RoundedCornerShape(15.dp),
                            tintColor = if (selected) colors.accentEmerald.copy(alpha = 0.20f) else colors.glassSubtle,
                            accentBorder = if (selected) colors.accentEmerald else null,
                            onClick = { onSelectSingerGroup(group) },
                            modifier = Modifier.testTag("singer_group_${group.name.lowercase()}")
                        ) {
                            Text(
                                text = group.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) colors.accentEmerald else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            item(key = "all_singers_carousel") {
                val openInLofiMode = uiState.selectedSingerGroup == SingerGroup.LOFI
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(uiState.featuredSingersForGroup, key = { it.id }) { artist ->
                        ArtistAvatarCard(
                            artist = artist,
                            onClick = { onOpenArtist(artist, openInLofiMode) }
                        )
                    }
                }
            }

            // Spotify Catalog & Synced Library Banner
            item(key = "spotify_catalog_strip") {
                val spotify = uiState.spotifySession
                GlassPanel(
                    shape = RoundedCornerShape(22.dp),
                    tintColor = colors.glassMedium,
                    accentBorder = colors.accentEmerald.copy(alpha = 0.6f),
                    onClick = {
                        if (spotify.isConnected && uiState.spotifySavedTracks.isNotEmpty()) {
                            onPlayTracks(uiState.spotifySavedTracks, 0, false, "Spotify Liked Songs")
                        } else {
                            onConnectSpotify()
                        }
                    },
                    modifier = Modifier.testTag("home_spotify_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.accentEmerald.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AuraIcons.SpotifyWaves,
                                contentDescription = "Spotify Catalog",
                                tint = colors.accentEmerald,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (spotify.isConnected) {
                                    "Spotify Connected • ${spotify.displayName.ifBlank { "Your Library" }}"
                                } else {
                                    "Full-Length Spotify Alternative Active"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (spotify.isConnected) {
                                    "${uiState.spotifySavedTracks.size} Liked Songs • ${uiState.spotifyPlaylists.size} Playlists ready"
                                } else {
                                    "All Old/New Hindi, Bhojpuri, Punjabi, Haryanvi & Global songs active • Optional Spotify link"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (spotify.isConnected) "Play" else "Link",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.accentEmerald
                        )
                    }
                }
            }

            if (uiState.spotifyPlaylists.isNotEmpty()) {
                item(key = "spotify_playlists_carousel") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.spotifyPlaylists, key = { it.id }) { spPlaylist ->
                            GlassAlbumCard(
                                album = spPlaylist,
                                onOpenAlbum = { onOpenAlbum(spPlaylist) },
                                onPlayAlbum = { onPlayAlbum(spPlaylist) }
                            )
                        }
                    }
                }
            }
        }

        // Recently Played Carousel (shows whenever user has play history)
        if (recentPlayed.isNotEmpty()) {
            item(key = "home_recent_played_header") {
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
                            text = "Recently Played",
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
                            .clickable(onClick = onClearPlayHistory)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("home_clear_recent_play_button")
                    )
                }
            }

            item(key = "home_recent_played_carousel") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(recentPlayed.take(12), key = { _, t -> "recent_home_${t.id}" }) { index, track ->
                        val isActive = uiState.playback.currentTrack?.id == track.id
                        SuggestedTrackGlassCard(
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

        // Music Albums Horizontal Liquid Glass Carousel (Hindi Music Albums shown prominently on Home)
        if (albums.isNotEmpty() && !uiState.settings.offlineOnlyMode) {
            item(key = "albums_section_header") {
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
                            imageVector = AuraIcons.AlbumDisc,
                            contentDescription = null,
                            tint = colors.accentPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${uiState.selectedCategory.label} Music Albums",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = "${albums.size} albums",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentPrimary
                    )
                }
            }

            item(key = "albums_carousel") {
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

        // Suggest New Music Option Card & Live Rotating Fresh Picks
        item(key = "suggest_new_music_section") {
            GlassPanel(
                shape = RoundedCornerShape(26.dp),
                tintColor = colors.glassSubtle,
                accentBorder = colors.accentEmerald.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Suggest New Music",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Fresh full-length discoveries picked for you",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(listOf(colors.accentEmerald, colors.accentPrimary))
                                )
                                .clickable(enabled = !uiState.isLoadingSuggestions) {
                                    onSuggestNewMusic(uiState.selectedSuggestionVibe)
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp)
                                .testTag("suggest_new_music_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (uiState.isLoadingSuggestions) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        color = colors.onAccent,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = "Suggest New",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onAccent
                                )
                            }
                        }
                    }

                    // Vibe Selector Pills for Suggestions
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SUGGESTION_VIBES, key = { it }) { vibe ->
                            val selected = uiState.selectedSuggestionVibe == vibe
                            GlassPanel(
                                shape = RoundedCornerShape(14.dp),
                                tintColor = if (selected) colors.accentEmerald.copy(alpha = 0.22f) else colors.glassMedium,
                                accentBorder = if (selected) colors.accentEmerald else null,
                                onClick = { onSuggestNewMusic(vibe) },
                                modifier = Modifier.testTag("suggest_vibe_${vibe.lowercase().replace(" ", "_")}")
                            ) {
                                Text(
                                    text = vibe,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) colors.accentEmerald else colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    if (suggested.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            itemsIndexed(suggested.take(10), key = { _, t -> "sugg_${t.id}" }) { index, track ->
                                val isActive = uiState.playback.currentTrack?.id == track.id
                                SuggestedTrackGlassCard(
                                    track = track,
                                    isActive = isActive,
                                    isPlaying = isActive && uiState.playback.showPauseButton,
                                    activePositionMs = uiState.playback.positionMs,
                                    activeDurationMs = uiState.playback.durationMs,
                                    onClick = {
                                        onPlayTracks(suggested, index, null, "Suggested New • ${uiState.selectedSuggestionVibe}")
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Featured Glass Hero Banner
        if (tracks.isNotEmpty()) {
            item(key = "hero_banner") {
                val heroTrack = tracks.first()
                val totalCollectionMs = tracks.sumOf { it.durationMs }
                val sessionTitle = if (uiState.settings.offlineOnlyMode) {
                    "Download List"
                } else {
                    "${uiState.selectedCategory.label} Full Album Mix"
                }

                GlassPanel(
                    shape = RoundedCornerShape(28.dp),
                    tintColor = colors.glassMedium,
                    accentBorder = colors.accentPrimary.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TrackArtwork(
                            artworkUrl = heroTrack.artworkUrl,
                            localKey = heroTrack.localArtworkKey,
                            contentDescription = "Featured track art",
                            modifier = Modifier
                                .size(88.dp)
                                .clip(RoundedCornerShape(20.dp))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${uiState.selectedCategory.label.uppercase()} • ${formatAlbumDuration(totalCollectionMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accentPrimary
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = heroTrack.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${heroTrack.artist} • ${tracks.size} full songs",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.horizontalGradient(listOf(colors.accentPrimary, colors.accentEmerald))
                                        )
                                        .clickable { onPlayTracks(tracks, 0, false, sessionTitle) }
                                        .padding(horizontal = 15.dp, vertical = 8.dp)
                                        .testTag("hero_play_all_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = AuraIcons.Play,
                                            contentDescription = null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.action_play_all),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.onAccent
                                        )
                                    }
                                }

                                GlassPanel(
                                    shape = RoundedCornerShape(16.dp),
                                    tintColor = colors.glassStrong,
                                    onClick = { onPlayTracks(tracks, 0, true, sessionTitle) },
                                    modifier = Modifier.testTag("hero_shuffle_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = AuraIcons.Shuffle,
                                            contentDescription = null,
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.action_shuffle),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Track Section Header
        item(key = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val eraPrefix = when {
                    uiState.selectedCategory.supportsEraFilter && uiState.selectedEra == SongEra.NEW -> "New "
                    uiState.selectedCategory.supportsEraFilter && uiState.selectedEra == SongEra.OLD -> "Old "
                    else -> ""
                }
                Text(
                    text = if (uiState.settings.offlineOnlyMode) {
                        "Offline Ready (${tracks.size})"
                    } else {
                        "$eraPrefix${uiState.selectedCategory.label} Full Songs"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )

                if (uiState.isLoadingCatalog) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = colors.accentPrimary,
                        strokeWidth = 2.dp
                    )
                } else if (tracks.isNotEmpty()) {
                    Text(
                        text = "${tracks.size} songs",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentPrimary
                    )
                }
            }
        }

        // Empty State or Track Rows
        if (tracks.isEmpty() && !uiState.isLoadingCatalog) {
            item(key = "empty_discover") {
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
                            text = "Open Settings to refresh music or import audio, or switch category above.",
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
        }
    }
}

@Composable
private fun SuggestedTrackGlassCard(
    track: TrackEntity,
    isActive: Boolean,
    isPlaying: Boolean,
    activePositionMs: Long = 0L,
    activeDurationMs: Long = 0L,
    onClick: () -> Unit
) {
    val colors = AuraGlassTheme.colors
    val effectiveDuration = if (isActive && activeDurationMs > 1_000L) activeDurationMs else track.durationMs
    GlassPanel(
        modifier = Modifier.width(148.dp),
        shape = RoundedCornerShape(20.dp),
        tintColor = if (isActive) colors.accentPrimary.copy(alpha = 0.16f) else colors.glassMedium,
        accentBorder = if (isActive) colors.accentPrimary else null,
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(9.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                TrackArtwork(
                    artworkUrl = track.artworkUrl,
                    localKey = track.localArtworkKey,
                    contentDescription = track.title,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.elevated.copy(alpha = 0.88f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (isActive) {
                            "${formatTimeMs(activePositionMs)} / ${formatTimeMs(effectiveDuration)}"
                        } else {
                            "${track.genre} • ${formatTimeMs(effectiveDuration)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(colors.accentPrimary, colors.accentEmerald))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isActive && isPlaying) AuraIcons.Pause else AuraIcons.Play,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (isActive) colors.accentPrimary else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
        shape = RoundedCornerShape(14.dp),
        tintColor = dotColor.copy(alpha = 0.14f),
        accentBorder = dotColor.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = dotColor
            )
        }
    }
}
