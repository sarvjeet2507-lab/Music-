package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.example.data.local.AuraDatabase
import com.example.data.local.MusicDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.PreferencesRepository
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.StarterCatalog
import com.example.data.local.TrackEntity
import com.example.data.local.TrackSourceType
import com.example.data.local.UserSettings
import com.example.data.remote.LatestMusicApi
import com.example.data.remote.LyricsService
import com.example.data.remote.MusicAlbum
import com.example.data.remote.MusicArtist
import com.example.data.remote.MusicCategory
import com.example.data.remote.OfflineDownloadManager
import com.example.data.remote.SongEra
import com.example.data.remote.SpotifyApi
import com.example.data.remote.SpotifyAuthManager
import com.example.data.remote.SpotifySessionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MusicRepository(private val context: Context) {
    private val dao: MusicDao = AuraDatabase.getInstance(context).musicDao()
    val spotifyAuth = SpotifyAuthManager(context)
    private val spotifyApi = SpotifyApi(spotifyAuth)
    private val api = LatestMusicApi(spotifyApi)
    val downloadManager = OfflineDownloadManager(context)
    val preferences = PreferencesRepository(context)

    val allTracks: Flow<List<TrackEntity>> = dao.observeAllTracks()
        .map { list -> list.filter { LatestMusicApi.isFullLengthPlayableTrack(it) } }
    val offlineTracks: Flow<List<TrackEntity>> = dao.observeOfflineTracks()
    val favoriteTracks: Flow<List<TrackEntity>> = dao.observeFavoriteTracks()
        .map { list -> list.filter { LatestMusicApi.isFullLengthPlayableTrack(it) } }
    val recentlyPlayedTracks: Flow<List<TrackEntity>> = dao.observeRecentlyPlayedTracks()
        .map { list -> list.filter { LatestMusicApi.isFullLengthPlayableTrack(it) } }
    val searchHistory: Flow<List<SearchHistoryEntity>> = dao.observeSearchHistory()
    val playlistsWithTracks: Flow<List<PlaylistWithTracks>> = dao.observePlaylistsWithTracks()
    val userSettings: Flow<UserSettings> = preferences.settingsFlow
    val spotifySessionState: Flow<SpotifySessionState> = spotifyAuth.sessionStateFlow
    val downloadProgress: StateFlow<Map<String, Float>> = downloadManager.downloadProgress

    suspend fun ensureStarterData() = withContext(Dispatchers.IO) {
        dao.clearLegacyPreviewTracks()
        if (dao.getTrackCount() == 0) {
            val mixes = StarterCatalog.fullLengthMixes()
            dao.insertTracksIgnore(mixes)

            if (dao.getPlaylistCount() == 0) {
                val p1 = dao.insertPlaylist(
                    PlaylistEntity(
                        name = "Midnight Glass",
                        description = "Atmospheric ambient & luminous late-night streams",
                        accentKey = "aurora"
                    )
                )
                val p2 = dao.insertPlaylist(
                    PlaylistEntity(
                        name = "Solstice Focus",
                        description = "Warm rhythmic sessions ready to cache offline",
                        accentKey = "solstice"
                    )
                )
                mixes.take(3).forEach { track ->
                    dao.addTrackToPlaylist(PlaylistTrackCrossRef(p1, track.id))
                }
                mixes.drop(2).take(3).forEach { track ->
                    dao.addTrackToPlaylist(PlaylistTrackCrossRef(p2, track.id))
                }
            }
        }
    }

    suspend fun updateTrackDuration(trackId: String, durationMs: Long) {
        if (durationMs <= 1_000L) return
        val existing = dao.getTrackById(trackId)
        if (durationMs < 60_000L && existing != null && !existing.isOfflineAvailable &&
            existing.sourceType != TrackSourceType.LOCAL_FILE
        ) {
            dao.deleteTrackById(trackId)
            return
        }
        dao.updateTrackDuration(trackId, durationMs)
    }

    suspend fun fetchLatestCategory(
        category: MusicCategory,
        refreshSeed: Int = 0,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet(),
        era: SongEra = SongEra.ALL,
        page: Int = 1,
        strictExclude: Boolean = false
    ): Result<List<TrackEntity>> {
        if (category == MusicCategory.FULL_MIXES) {
            val mixes = StarterCatalog.fullLengthMixes()
            return Result.success(if (refreshSeed > 0) mixes.shuffled() else mixes)
        }
        val result = api.fetchCategoryTracks(
            category = category,
            refreshSeed = refreshSeed,
            excludeIds = excludeIds,
            excludeTitleKeys = excludeTitleKeys,
            era = era,
            page = page,
            strictExclude = strictExclude
        )
        result.getOrNull()?.let { fetched ->
            cacheTracks(fetched)
        }
        return result
    }

    suspend fun fetchLatestAlbums(
        category: MusicCategory,
        seedTracks: List<TrackEntity>,
        refreshSeed: Int = 0,
        era: SongEra = SongEra.ALL
    ): Result<List<com.example.data.remote.MusicAlbum>> {
        val result = api.fetchCategoryAlbums(category, seedTracks, refreshSeed = refreshSeed, era = era)
        result.getOrNull()?.forEach { album ->
            cacheTracks(album.tracks)
        }
        return result
    }

    suspend fun searchLiveAlbums(query: String): Result<List<com.example.data.remote.MusicAlbum>> {
        val result = api.searchAlbums(query = query)
        result.getOrNull()?.forEach { album ->
            cacheTracks(album.tracks)
        }
        return result
    }

    suspend fun fetchAlbumTracks(album: com.example.data.remote.MusicAlbum): Result<List<TrackEntity>> {
        val result = api.fetchAlbumTracks(album)
        result.getOrNull()?.let { tracks ->
            cacheTracks(tracks)
        }
        return result
    }

    suspend fun searchLiveMusic(query: String): Result<List<TrackEntity>> {
        val result = api.searchTracks(query = query, limit = 55)
        result.getOrNull()?.let { fetched ->
            cacheTracks(fetched)
        }
        return result
    }

    suspend fun searchLiveArtists(query: String): Result<List<MusicArtist>> {
        return api.searchArtists(query = query, limit = 14)
    }

    suspend fun fetchArtistProfile(artist: MusicArtist): Result<MusicArtist> {
        val result = api.fetchArtistProfile(artist)
        result.getOrNull()?.let { enriched ->
            val combined = (enriched.tracks + enriched.lofiTracks).distinctBy { it.id }
            cacheTracks(combined)
        }
        return result
    }

    suspend fun fetchMoreArtistTracks(
        artist: MusicArtist,
        page: Int,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet()
    ): Result<List<TrackEntity>> {
        val result = api.fetchMoreArtistTracks(
            artist = artist,
            page = page,
            excludeIds = excludeIds,
            excludeTitleKeys = excludeTitleKeys
        )
        result.getOrNull()?.let { extra ->
            cacheTracks(extra)
        }
        return result
    }

    suspend fun fetchMoreArtistLofiTracks(
        artist: MusicArtist,
        page: Int,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet()
    ): Result<List<TrackEntity>> {
        val result = api.fetchMoreArtistLofiTracks(
            artist = artist,
            page = page,
            excludeIds = excludeIds,
            excludeTitleKeys = excludeTitleKeys
        )
        result.getOrNull()?.let { extra ->
            cacheTracks(extra)
        }
        return result
    }

    suspend fun cacheTracks(tracks: List<TrackEntity>) {
        val fullLength = tracks.filter { LatestMusicApi.isFullLengthPlayableTrack(it) }
        if (fullLength.isNotEmpty()) {
            dao.insertTracksIgnore(fullLength)
        }
    }

    suspend fun resolvePlayableTrack(track: TrackEntity): TrackEntity {
        val resolved = api.resolvePlayableStreamForTrack(track)
        if (resolved.streamUrl.startsWith("https://") &&
            LatestMusicApi.isFullLengthPlayableTrack(resolved) &&
            resolved.streamUrl != track.streamUrl
        ) {
            dao.upsertTrack(resolved)
        }
        return resolved
    }

    suspend fun fetchSpotifySavedTracks(): Result<List<TrackEntity>> {
        val res = spotifyApi.fetchUserSavedTracks(limit = 35)
        res.getOrNull()?.let { list ->
            if (list.isNotEmpty()) dao.insertTracksIgnore(list)
        }
        return res
    }

    suspend fun fetchSpotifyPlaylists(): Result<List<MusicAlbum>> {
        return spotifyApi.fetchUserPlaylists(limit = 15)
    }

    suspend fun fetchSuggestedNewMusic(
        seed: Int,
        vibeFilter: String? = null,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet()
    ): Result<List<TrackEntity>> {
        val result = api.fetchSuggestedNewMusic(seed, vibeFilter, excludeIds, excludeTitleKeys)
        result.getOrNull()?.let { fetched ->
            cacheTracks(fetched)
        }
        return result
    }

    suspend fun fetchCategoryTrendingRecommended(
        category: MusicCategory,
        refreshSeed: Int = 0,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet()
    ): Result<List<TrackEntity>> {
        val result = api.fetchCategoryTrendingRecommended(
            category = category,
            refreshSeed = refreshSeed,
            excludeIds = excludeIds,
            excludeTitleKeys = excludeTitleKeys
        )
        result.getOrNull()?.let { fetched ->
            cacheTracks(fetched)
        }
        return result
    }

    suspend fun saveTrackToLibrary(track: TrackEntity) {
        cacheTracks(listOf(track))
    }

    suspend fun saveTracksToLibrary(tracks: List<TrackEntity>) {
        cacheTracks(tracks)
    }

    data class RestoredPlaybackSession(
        val queue: List<TrackEntity>,
        val startIndex: Int,
        val positionMs: Long,
        val albumTitle: String?
    )

    suspend fun saveLastPlaybackSnapshot(
        track: TrackEntity,
        queue: List<TrackEntity>,
        positionMs: Long,
        albumTitle: String?
    ) {
        runCatching {
            val activeIdx = queue.indexOfFirst { it.id == track.id }
            val compactQueue = if (activeIdx >= 0) {
                val windowStart = (activeIdx - 10).coerceAtLeast(0)
                val sliced = queue.drop(windowStart).take(40)
                if (sliced.any { it.id == track.id }) sliced else (listOf(track) + sliced).distinctBy { it.id }.take(40)
            } else {
                (listOf(track) + queue).distinctBy { it.id }.take(40)
            }
            dao.insertTracksIgnore(compactQueue)
            preferences.saveLastPlayback(
                trackId = track.id,
                queueIds = compactQueue.map { it.id },
                positionMs = positionMs,
                albumTitle = albumTitle
            )
        }
    }

    suspend fun loadLastPlaybackSnapshot(): RestoredPlaybackSession? {
        return runCatching {
            val snapshot = preferences.getLastPlaybackSnapshot()
            if (snapshot != null) {
                val allIds = (listOf(snapshot.trackId) + snapshot.queueIds).distinct().take(40)
                val fetchedById = if (allIds.isNotEmpty()) {
                    dao.getTracksByIds(allIds)
                        .filter { LatestMusicApi.isFullLengthPlayableTrack(it) }
                        .associateBy { it.id }
                } else {
                    emptyMap()
                }
                val orderedQueue = snapshot.queueIds.mapNotNull { fetchedById[it] }.ifEmpty {
                    listOfNotNull(fetchedById[snapshot.trackId])
                }
                val ensuredQueue = if (orderedQueue.any { it.id == snapshot.trackId }) {
                    orderedQueue
                } else {
                    listOfNotNull(fetchedById[snapshot.trackId]) + orderedQueue
                }
                if (ensuredQueue.isNotEmpty()) {
                    val idx = ensuredQueue.indexOfFirst { it.id == snapshot.trackId }.coerceAtLeast(0)
                    return@runCatching RestoredPlaybackSession(
                        queue = ensuredQueue,
                        startIndex = idx,
                        positionMs = snapshot.positionMs,
                        albumTitle = snapshot.albumTitle
                    )
                }
            }
            val fallbackRecent = dao.getMostRecentlyPlayedTrack()
                ?.takeIf { LatestMusicApi.isFullLengthPlayableTrack(it) }
                ?: return@runCatching null
            RestoredPlaybackSession(
                queue = listOf(fallbackRecent),
                startIndex = 0,
                positionMs = 0L,
                albumTitle = fallbackRecent.album
            )
        }.getOrNull()
    }

    suspend fun recordTrackPlayed(track: TrackEntity) {
        val now = System.currentTimeMillis()
        dao.insertTracksIgnore(listOf(track.copy(lastPlayedAt = now)))
        dao.markTrackPlayed(track.id, now)
    }

    suspend fun clearPlayHistory() {
        dao.clearPlayHistory()
    }

    suspend fun recordSearchQuery(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.length < 2) return
        dao.upsertSearchHistory(
            SearchHistoryEntity(
                query = clean,
                searchedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteSearchHistoryItem(query: String) {
        dao.deleteSearchHistoryItem(query)
    }

    suspend fun clearSearchHistory() {
        dao.clearSearchHistory()
    }

    suspend fun toggleFavorite(track: TrackEntity): Boolean {
        dao.insertTracksIgnore(listOf(track))
        val currentInDb = dao.getTrackById(track.id)?.isFavorite ?: track.isFavorite
        val nextFavorite = !currentInDb
        dao.updateFavorite(track.id, nextFavorite)
        return nextFavorite
    }

    suspend fun setTracksFavorite(tracks: List<TrackEntity>, isFavorite: Boolean) {
        if (tracks.isEmpty()) return
        dao.insertTracksIgnore(tracks)
        for (track in tracks) {
            dao.updateFavorite(track.id, isFavorite)
        }
    }

    suspend fun setTrackIdsFavorite(trackIds: Collection<String>, isFavorite: Boolean) {
        for (trackId in trackIds) {
            dao.updateFavorite(trackId, isFavorite)
        }
    }

    suspend fun downloadTrackForOffline(track: TrackEntity): Result<TrackEntity> {
        dao.insertTracksIgnore(listOf(track))
        val downloadResult = downloadManager.downloadTrack(track)
        return downloadResult.map { offline ->
            dao.updateOfflineFile(track.id, offline.localPath, offline.sizeBytes)
            val saved = track.copy(localFilePath = offline.localPath, fileSizeBytes = offline.sizeBytes)
            runCatching {
                LyricsService.init(context)
                LyricsService.getLyricsForTrack(saved)
            }
            saved
        }
    }

    suspend fun removeOfflineCopy(track: TrackEntity) = withContext(Dispatchers.IO) {
        downloadManager.deleteOfflineFile(track.localFilePath)
        if (track.sourceType == TrackSourceType.LOCAL_FILE) {
            dao.deleteTrackById(track.id)
        } else {
            dao.updateOfflineFile(track.id, null, 0L)
        }
    }

    suspend fun importLocalAudio(uri: Uri): Result<TrackEntity> = withContext(Dispatchers.IO) {
        val id = "local_${UUID.randomUUID().toString().take(8)}"
        val copyResult = downloadManager.copyDocumentUriToOffline(uri, id)
        copyResult.map { (offlineResult, fallbackTitle) ->
            var title = fallbackTitle
            var artist = "Local Device"
            var album = "Offline Import"
            var durationMs = 180_000L

            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(offlineResult.localPath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() }?.let { album = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.takeIf { it > 0L }?.let { durationMs = it }
            } catch (_: Exception) {
                // Keep safe fallback metadata
            } finally {
                runCatching { retriever.release() }
            }

            val artKeys = listOf("aurora", "solstice", "velvet", "horizon")
            val track = TrackEntity(
                id = id,
                title = title,
                artist = artist,
                album = album,
                genre = "Offline",
                durationMs = durationMs,
                streamUrl = "",
                localArtworkKey = artKeys[Math.abs(id.hashCode()) % artKeys.size],
                localFilePath = offlineResult.localPath,
                fileSizeBytes = offlineResult.sizeBytes,
                sourceType = TrackSourceType.LOCAL_FILE
            )
            dao.upsertTrack(track)
            track
        }
    }

    suspend fun addCustomStream(title: String, artist: String, streamUrl: String): Result<TrackEntity> {
        val cleanUrl = streamUrl.trim()
        if (!cleanUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Stream URL must start with https://"))
        }
        val cleanTitle = title.trim().ifBlank { "Custom Audio Stream" }
        val cleanArtist = artist.trim().ifBlank { "Live Stream" }
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        val artKeys = listOf("aurora", "solstice", "velvet", "horizon")
        val track = TrackEntity(
            id = id,
            title = cleanTitle,
            artist = cleanArtist,
            album = "Custom Streams",
            genre = "Custom",
            durationMs = 240_000L,
            streamUrl = cleanUrl,
            localArtworkKey = artKeys[Math.abs(id.hashCode()) % artKeys.size],
            sourceType = TrackSourceType.CUSTOM_URL
        )
        dao.upsertTrack(track)
        return Result.success(track)
    }

    suspend fun createPlaylist(name: String, description: String, accentKey: String): Long {
        return dao.insertPlaylist(
            PlaylistEntity(
                name = name.trim(),
                description = description.trim(),
                accentKey = accentKey
            )
        )
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylistById(playlistId)
    }

    suspend fun deletePlaylists(playlistIds: Collection<Long>) {
        for (id in playlistIds) {
            dao.deletePlaylistById(id)
        }
    }

    suspend fun addTrackToPlaylist(playlistId: Long, track: TrackEntity) {
        dao.insertTracksIgnore(listOf(track))
        dao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId = playlistId, trackId = track.id))
    }

    suspend fun addTracksToPlaylist(playlistId: Long, tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        dao.insertTracksIgnore(tracks)
        val baseTime = System.currentTimeMillis()
        tracks.forEachIndexed { index, track ->
            dao.addTrackToPlaylist(
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = track.id,
                    addedAt = baseTime + index
                )
            )
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        dao.removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun removeTracksFromPlaylist(playlistId: Long, trackIds: Collection<String>) {
        for (trackId in trackIds) {
            dao.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun getOfflineStorageBytes(): Long = downloadManager.calculateTotalOfflineBytes()

    fun isLocalFileValid(track: TrackEntity): Boolean {
        val path = track.localFilePath ?: return false
        return File(path).let { it.exists() && it.length() > 0L }
    }
}
