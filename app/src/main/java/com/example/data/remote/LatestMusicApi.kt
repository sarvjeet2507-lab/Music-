package com.example.data.remote

import com.example.data.local.TrackEntity
import com.example.data.local.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class MusicCategory(
    val label: String,
    val primaryQuery: String,
    val secondaryQuery: String,
    val audiusGenre: String?,
    val fallbackArtKey: String
) {
    HINDI("Hindi", "hindi bollywood song", "hindi", null, "solstice"),
    BOLLYWOOD("Bollywood", "bollywood song", "bollywood hits", null, "solstice"),
    SOUTH_SONGS("South Songs", "south indian tamil telugu hit song", "anirudh tamil telugu song", null, "aurora"),
    SUPERHIT_BGM("Superhit BGM", "kgf vikram leo mass bgm theme", "south movie mass bgm", null, "velvet"),
    LOFI_ALL("Lo-Fi Singers", "arijit singh lofi slowed reverb", "hindi lofi slowed reverb", null, "horizon"),
    BHOJPURI("Bhojpuri", "bhojpuri song", "bhojpuri", null, "aurora"),
    PUNJABI("Punjabi", "punjabi song", "punjabi hits", null, "solstice"),
    PHONK("Phonk", "phonk drift bass", "brazilian phonk", null, "velvet"),
    HIP_HOP("Hip-Hop", "hip hop rap", "desi hip hop", "Hip-Hop/Rap", "velvet"),
    LATEST_HITS("Trending", "trending hits", "new release", null, "aurora"),
    CHILL("Lo-Fi & Chill", "lofi hindi chill", "chill beats", null, "horizon"),
    FULL_MIXES("Full Mixes", "", "", null, "aurora")
}

data class MusicAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val artworkUrl: String,
    val localArtworkKey: String,
    val tracks: List<TrackEntity> = emptyList(),
    val expectedTrackCount: Int = tracks.size,
    val totalDurationMs: Long = tracks.sumOf { it.durationMs }
) {
    val resolvedTrackCount: Int
        get() = if (tracks.isNotEmpty()) tracks.size else expectedTrackCount.coerceAtLeast(0)

    val resolvedTotalDurationMs: Long
        get() = if (tracks.isNotEmpty()) tracks.sumOf { it.durationMs } else totalDurationMs
}

/**
 * Streams full-length tracks & full music albums with their actual complete durations
 * (no 30-second previews) via the public Audius REST API v1 and Internet Archive
 * multi-track full-length album fallback.
 */
class LatestMusicApi(
    private val spotifyApi: SpotifyApi? = null
) {

    companion object {
        private const val AUDIUS_BASE = "https://api.audius.co/v1"
        private const val APP_NAME = "AuraPlay"
        private const val MIN_FULL_SONG_SECONDS = 60
    }

    suspend fun fetchCategoryTracks(
        category: MusicCategory,
        limit: Int = 25,
        refreshSeed: Int = 0,
        excludeIds: Set<String> = emptySet()
    ): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        if (category == MusicCategory.FULL_MIXES) {
            return@withContext Result.success(emptyList())
        }

        val collected = LinkedHashMap<String, TrackEntity>()
        val queries = freshQueriesForCategory(category, refreshSeed)
        val primaryQ = queries.first
        val secondaryQ = queries.second

        when (category) {
            MusicCategory.LATEST_HITS -> {
                val timeWindow = when (Math.abs(refreshSeed) % 3) {
                    1 -> "month"
                    2 -> "allTime"
                    else -> "week"
                }
                fetchAudiusTrending(genre = null, genreLabel = category.label, fallbackArtKey = category.fallbackArtKey, limit = limit, time = timeWindow)
                    .forEach { collected[it.id] = it }
                if (refreshSeed > 0) {
                    fetchAudiusSearch(query = primaryQ, genreLabel = category.label, fallbackArtKey = category.fallbackArtKey, limit = 15)
                        .forEach { collected[it.id] = it }
                }
            }

            MusicCategory.HIP_HOP -> {
                if (refreshSeed == 0) {
                    fetchAudiusTrending(genre = "Hip-Hop/Rap", genreLabel = "Hip-Hop", fallbackArtKey = category.fallbackArtKey, limit = 15)
                        .forEach { collected[it.id] = it }
                }
                fetchAudiusSearch(query = primaryQ, genreLabel = "Hip-Hop", fallbackArtKey = category.fallbackArtKey, limit = 18)
                    .forEach { collected[it.id] = it }
                fetchAudiusSearch(query = secondaryQ, genreLabel = "Hip-Hop", fallbackArtKey = category.fallbackArtKey, limit = 15)
                    .forEach { collected[it.id] = it }
            }

            MusicCategory.PUNJABI -> {
                fetchAudiusSearch(query = primaryQ, genreLabel = "Punjabi", fallbackArtKey = category.fallbackArtKey, limit = 18)
                    .forEach { collected[it.id] = it }
                if (collected.size < 14 || refreshSeed > 0) {
                    fetchAudiusSearch(query = secondaryQ, genreLabel = "Punjabi", fallbackArtKey = category.fallbackArtKey, limit = 18)
                        .forEach { collected[it.id] = it }
                }
                if (collected.size < 10) {
                    fetchInternetArchiveFullSongs(query = "punjabi song", genreLabel = "Punjabi", fallbackArtKey = category.fallbackArtKey, limit = 12)
                        .forEach { collected[it.id] = it }
                }
            }

            MusicCategory.PHONK -> {
                fetchAudiusSearch(query = primaryQ, genreLabel = "Phonk", fallbackArtKey = category.fallbackArtKey, limit = 18)
                    .forEach { collected[it.id] = it }
                fetchAudiusSearch(query = secondaryQ, genreLabel = "Phonk", fallbackArtKey = category.fallbackArtKey, limit = 15)
                    .forEach { collected[it.id] = it }
            }

            MusicCategory.HINDI -> {
                fetchAudiusSearch(query = primaryQ, genreLabel = "Hindi", fallbackArtKey = category.fallbackArtKey, limit = 18)
                    .forEach { collected[it.id] = it }
                if (collected.size < 14 || refreshSeed > 0) {
                    fetchAudiusSearch(query = secondaryQ, genreLabel = "Hindi", fallbackArtKey = category.fallbackArtKey, limit = 18)
                        .forEach { collected[it.id] = it }
                }
                if (collected.size < 10) {
                    fetchInternetArchiveFullSongs(query = "hindi song", genreLabel = "Hindi", fallbackArtKey = category.fallbackArtKey, limit = 12)
                        .forEach { collected[it.id] = it }
                }
            }

            MusicCategory.BOLLYWOOD -> {
                fetchAudiusSearch(query = primaryQ, genreLabel = "Bollywood", fallbackArtKey = category.fallbackArtKey, limit = 18)
                    .forEach { collected[it.id] = it }
                if (collected.size < 14 || refreshSeed > 0) {
                    fetchAudiusSearch(query = secondaryQ, genreLabel = "Bollywood", fallbackArtKey = category.fallbackArtKey, limit = 18)
                        .forEach { collected[it.id] = it }
                }
                if (collected.size < 10) {
                    fetchInternetArchiveFullSongs(query = "bollywood song", genreLabel = "Bollywood", fallbackArtKey = category.fallbackArtKey, limit = 12)
                        .forEach { collected[it.id] = it }
                }
            }

            MusicCategory.SOUTH_SONGS -> {
                fetchAudiusSearch(query = primaryQ, genreLabel = "South", fallbackArtKey = category.fallbackArtKey, limit = 16)
                    .forEach { collected[it.id] = it }
                fetchAudiusSearch(query = secondaryQ, genreLabel = "South", fallbackArtKey = category.fallbackArtKey, limit = 14)
                    .forEach { collected[it.id] = it }
                SingersCatalog.searchDeezerTracks(primaryQ, genreLabel = "South", fallbackArtKey = category.fallbackArtKey, limit = 12)
                    .forEach { collected.putIfAbsent(it.id, it) }
                if (collected.size < 12) {
                    SingersCatalog.searchItunesTracks(secondaryQ, genreLabel = "South", fallbackArtKey = category.fallbackArtKey, limit = 10)
                        .forEach { collected.putIfAbsent(it.id, it) }
                }
            }

            MusicCategory.SUPERHIT_BGM -> {
                fetchAudiusSearch(query = primaryQ, genreLabel = "Superhit BGM", fallbackArtKey = category.fallbackArtKey, limit = 18)
                    .forEach { collected[it.id] = it }
                fetchAudiusSearch(query = secondaryQ, genreLabel = "Superhit BGM", fallbackArtKey = category.fallbackArtKey, limit = 16)
                    .forEach { collected[it.id] = it }
                SingersCatalog.searchDeezerTracks(primaryQ, genreLabel = "Superhit BGM", fallbackArtKey = category.fallbackArtKey, limit = 10)
                    .forEach { collected.putIfAbsent(it.id, it) }
            }

            MusicCategory.LOFI_ALL -> {
                fetchAudiusSearch(query = primaryQ, genreLabel = "Lo-Fi", fallbackArtKey = category.fallbackArtKey, limit = 18)
                    .forEach { collected[it.id] = it }
                fetchAudiusSearch(query = secondaryQ, genreLabel = "Lo-Fi", fallbackArtKey = category.fallbackArtKey, limit = 16)
                    .forEach { collected[it.id] = it }
                SingersCatalog.searchDeezerTracks(primaryQ, genreLabel = "Lo-Fi", fallbackArtKey = category.fallbackArtKey, limit = 10)
                    .forEach { collected.putIfAbsent(it.id, it) }
            }

            MusicCategory.BHOJPURI -> {
                fetchAudiusSearch(query = primaryQ, genreLabel = "Bhojpuri", fallbackArtKey = category.fallbackArtKey, limit = 18)
                    .forEach { collected[it.id] = it }
                if (collected.size < 14 || refreshSeed > 0) {
                    fetchAudiusSearch(query = secondaryQ, genreLabel = "Bhojpuri", fallbackArtKey = category.fallbackArtKey, limit = 18)
                        .forEach { collected[it.id] = it }
                }
                if (collected.size < 12) {
                    fetchInternetArchiveFullSongs(query = "bhojpuri song", genreLabel = "Bhojpuri", fallbackArtKey = category.fallbackArtKey, limit = 15)
                        .forEach { collected[it.id] = it }
                }
            }

            else -> {
                fetchAudiusSearch(query = primaryQ, genreLabel = category.label, fallbackArtKey = category.fallbackArtKey, limit = limit)
                    .forEach { collected[it.id] = it }
            }
        }

        if (collected.isEmpty()) {
            Result.failure(IllegalStateException("Could not load full-length tracks right now."))
        } else {
            val allFetched = collected.values.toList()
            val ordered = if (refreshSeed > 0 && excludeIds.isNotEmpty()) {
                val brandNew = allFetched.filterNot { it.id in excludeIds }.shuffled()
                val previous = allFetched.filter { it.id in excludeIds }.shuffled()
                (brandNew + previous).take(limit)
            } else if (refreshSeed > 0) {
                allFetched.shuffled().take(limit)
            } else {
                allFetched.take(limit)
            }
            Result.success(ordered)
        }
    }

    private fun freshQueriesForCategory(category: MusicCategory, seed: Int): Pair<String, String> {
        val pool: List<Pair<String, String>> = when (category) {
            MusicCategory.HINDI -> listOf(
                "hindi bollywood song" to "hindi",
                "new hindi song" to "bollywood hits",
                "hindi romantic song" to "bollywood remix",
                "hindi lofi song" to "indian pop hindi",
                "bollywood party song" to "hindi mashup"
            )
            MusicCategory.BOLLYWOOD -> listOf(
                "bollywood song" to "bollywood hits",
                "bollywood new song" to "bollywood romantic",
                "bollywood party song" to "bollywood dance",
                "bollywood movie song" to "bollywood classics",
                "bollywood lofi" to "bollywood mashup"
            )
            MusicCategory.SOUTH_SONGS -> listOf(
                "anirudh tamil hit song" to "telugu superhit song",
                "sid sriram tamil telugu" to "pushpa rrr south song",
                "tamil romantic hit song" to "malayalam kannada hit song",
                "devi sri prasad telugu hits" to "thaman south superhit",
                "yuvan shankar raja hits" to "south mass dance song"
            )
            MusicCategory.SUPERHIT_BGM -> listOf(
                "kgf bgm theme" to "vikram leo anirudh bgm",
                "salaar bgm mass" to "jailer hukum bgm theme",
                "pushpa bgm theme" to "baahubali rrr bgm",
                "mass south bgm theme" to "epic cinematic indian bgm",
                "animal bgm theme" to "bollywood south mass bgm"
            )
            MusicCategory.LOFI_ALL -> listOf(
                "arijit singh lofi slowed reverb" to "bollywood lofi slowed reverb",
                "atif aslam lofi slowed" to "punjabi lofi slowed reverb",
                "shreya ghoshal lofi" to "kishore kumar lofi chill",
                "sidhu moose wala lofi" to "jubin nautiyal lofi slowed",
                "hindi romantic lofi slowed" to "bhojpuri lofi chill"
            )
            MusicCategory.BHOJPURI -> listOf(
                "bhojpuri song" to "bhojpuri",
                "bhojpuri new song" to "bhojpuri dj",
                "bhojpuri hits" to "bhojpuri party",
                "bhojpuri remix" to "bhojpuri album"
            )
            MusicCategory.PUNJABI -> listOf(
                "punjabi song" to "punjabi hits",
                "punjabi new song" to "punjabi bass",
                "punjabi hip hop" to "punjabi remix",
                "punjabi party" to "punjabi pop"
            )
            MusicCategory.PHONK -> listOf(
                "phonk drift bass" to "brazilian phonk",
                "aggressive phonk" to "cowbell phonk",
                "phonk house" to "car bass phonk",
                "dark phonk" to "sigma phonk"
            )
            MusicCategory.HIP_HOP -> listOf(
                "hip hop rap" to "desi hip hop",
                "indian hip hop" to "trap rap beats",
                "underground hip hop" to "rap remix",
                "boom bap rap" to "club hip hop"
            )
            MusicCategory.LATEST_HITS -> listOf(
                "trending hits" to "new release",
                "viral music" to "top charts",
                "new music 2025" to "fresh pop hits"
            )
            MusicCategory.CHILL -> listOf(
                "lofi hindi chill" to "chill beats",
                "midnight lofi" to "ambient chill",
                "study lofi beats" to "relaxing instrumental"
            )
            MusicCategory.FULL_MIXES -> listOf("" to "")
        }
        return pool[Math.abs(seed) % pool.size]
    }

    suspend fun fetchCategoryAlbums(
        category: MusicCategory,
        seedTracks: List<TrackEntity> = emptyList(),
        limit: Int = 10,
        refreshSeed: Int = 0
    ): Result<List<MusicAlbum>> = withContext(Dispatchers.IO) {
        val collected = LinkedHashMap<String, MusicAlbum>()
        val queries = freshQueriesForCategory(category, refreshSeed)

        when (category) {
            MusicCategory.FULL_MIXES -> {
                if (seedTracks.isNotEmpty()) {
                    collected["album_full_mixes"] = MusicAlbum(
                        id = "album_full_mixes",
                        title = "Liquid Aurora Full Sessions",
                        artist = "AuraPlay Collective",
                        genre = "Full Mixes",
                        artworkUrl = seedTracks.first().artworkUrl,
                        localArtworkKey = "aurora",
                        tracks = seedTracks
                    )
                }
            }

            MusicCategory.LATEST_HITS -> {
                fetchAudiusTrendingAlbums(category.label, category.fallbackArtKey, limit)
                    .forEach { collected[it.id] = it }
            }

            else -> {
                fetchAudiusSearchAlbums(queries.first, category.label, category.fallbackArtKey, limit)
                    .forEach { collected[it.id] = it }
                if (collected.size < 4) {
                    fetchAudiusSearchAlbums(queries.second, category.label, category.fallbackArtKey, limit)
                        .forEach { collected[it.id] = it }
                }
                if (collected.size < 3 && (category == MusicCategory.HINDI || category == MusicCategory.BOLLYWOOD || category == MusicCategory.BHOJPURI || category == MusicCategory.PUNJABI)) {
                    fetchInternetArchiveAlbums(queries.second, category.label, category.fallbackArtKey, 4)
                        .forEach { collected[it.id] = it }
                }
            }
        }

        if (collected.size < 4 && seedTracks.size >= 2) {
            buildGroupedAlbumsFromTracks(seedTracks, category.label, category.fallbackArtKey)
                .forEach { album ->
                    if (collected.size < limit) collected.putIfAbsent(album.id, album)
                }
        }

        val rawAlbums = collected.values.toList()
        val orderedRaw = if (refreshSeed > 0) rawAlbums.shuffled() else rawAlbums
        // Resolve real tracklists for top Audius albums whose tracks aren't embedded
        // so album cards always display the exact summed song duration rather than estimates.
        val enrichedAlbums = coroutineScope {
            orderedRaw.take(limit).mapIndexed { index, album ->
                async {
                    if (album.tracks.isEmpty() && album.id.startsWith("audius_album_") && index < 6) {
                        val rawId = album.id.removePrefix("audius_album_")
                        val endpoint = "$AUDIUS_BASE/playlists/$rawId/tracks?app_name=$APP_NAME"
                        val fetchedTracks = fetchAudiusEndpoint(
                            endpoint = endpoint,
                            genreLabel = album.genre,
                            fallbackArtKey = album.localArtworkKey,
                            forcedAlbumTitle = album.title
                        )
                        if (fetchedTracks.isNotEmpty()) {
                            album.copy(
                                tracks = fetchedTracks,
                                expectedTrackCount = fetchedTracks.size,
                                totalDurationMs = fetchedTracks.sumOf { it.durationMs }
                            )
                        } else {
                            album
                        }
                    } else {
                        album
                    }
                }
            }.awaitAll().filter { it.resolvedTotalDurationMs > 0L && it.resolvedTrackCount > 0 }
        }
        Result.success(enrichedAlbums)
    }

    suspend fun searchAlbums(
        query: String,
        fallbackArtKey: String = "aurora",
        limit: Int = 10
    ): Result<List<MusicAlbum>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext Result.success(emptyList())

        val collected = LinkedHashMap<String, MusicAlbum>()
        coroutineScope {
            val audiusDef = async { fetchAudiusSearchAlbums(trimmed, "Album", fallbackArtKey, limit) }
            val deezerDef = async { SingersCatalog.searchDeezerAlbums(trimmed, fallbackArtKey, 6) }
            val spotifyDef = async { spotifyApi?.searchAlbums(trimmed, limit = 6).orEmpty() }

            spotifyDef.await().forEach { collected.putIfAbsent(it.id, it) }
            audiusDef.await().forEach { collected.putIfAbsent(it.id, it) }
            deezerDef.await().forEach { collected.putIfAbsent(it.id, it) }
        }

        if (collected.size < 3) {
            fetchInternetArchiveAlbums(trimmed, "Album", fallbackArtKey, 3)
                .forEach { collected.putIfAbsent(it.id, it) }
        }

        Result.success(collected.values.toList().take(limit))
    }

    suspend fun fetchAlbumTracks(album: MusicAlbum): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        if (album.tracks.isNotEmpty()) {
            return@withContext Result.success(album.tracks)
        }
        when {
            album.id.startsWith("audius_album_") -> {
                val rawId = album.id.removePrefix("audius_album_")
                val endpoint = "$AUDIUS_BASE/playlists/$rawId/tracks?app_name=$APP_NAME"
                val tracks = fetchAudiusEndpoint(
                    endpoint = endpoint,
                    genreLabel = album.genre,
                    fallbackArtKey = album.localArtworkKey,
                    forcedAlbumTitle = album.title
                )
                return@withContext if (tracks.isNotEmpty()) Result.success(tracks)
                else Result.failure(IllegalStateException("Album tracks unavailable right now."))
            }

            album.id.startsWith("deezer_album_") -> {
                val rawId = album.id.removePrefix("deezer_album_")
                val tracks = SingersCatalog.fetchDeezerAlbumTracks(
                    deezerAlbumId = rawId,
                    albumTitle = album.title,
                    artworkUrl = album.artworkUrl,
                    fallbackArtKey = album.localArtworkKey
                )
                return@withContext if (tracks.isNotEmpty()) Result.success(tracks)
                else Result.failure(IllegalStateException("Album tracks unavailable right now."))
            }

            album.id.startsWith("spotify_album_") -> {
                val rawId = album.id.removePrefix("spotify_album_")
                val tracks = spotifyApi?.fetchAlbumTracks(rawId, album.title, album.artworkUrl).orEmpty()
                return@withContext if (tracks.isNotEmpty()) Result.success(tracks)
                else Result.failure(IllegalStateException("Connect Spotify to load Spotify album tracks."))
            }

            album.id.startsWith("spotify_playlist_") -> {
                val rawId = album.id.removePrefix("spotify_playlist_")
                val tracks = spotifyApi?.fetchPlaylistTracks(rawId, album.title).orEmpty()
                return@withContext if (tracks.isNotEmpty()) Result.success(tracks)
                else Result.failure(IllegalStateException("Connect Spotify to load Spotify playlist tracks."))
            }
        }
        Result.success(album.tracks)
    }

    suspend fun searchTracks(
        query: String,
        genreTag: String? = null,
        fallbackArtKey: String = "aurora",
        limit: Int = 30
    ): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext Result.success(emptyList())

        val collected = LinkedHashMap<String, TrackEntity>()
        val seenTitleArtist = HashSet<String>()

        fun addUnique(tracks: List<TrackEntity>) {
            for (t in tracks) {
                val key = "${t.title.lowercase().trim()}|${t.artist.lowercase().substringBefore(',').trim()}"
                if (seenTitleArtist.add(key)) {
                    collected[t.id] = t
                }
            }
        }

        coroutineScope {
            val audiusDef = async {
                fetchAudiusSearch(
                    query = trimmed,
                    genreLabel = genreTag,
                    fallbackArtKey = fallbackArtKey,
                    limit = 18
                )
            }
            val spotifyDef = async {
                spotifyApi?.searchTracks(trimmed, limit = 16).orEmpty()
            }
            val deezerDef = async {
                SingersCatalog.searchDeezerTracks(
                    query = trimmed,
                    genreLabel = genreTag ?: "Singer Hits",
                    fallbackArtKey = fallbackArtKey,
                    limit = 16
                )
            }
            val itunesDef = async {
                SingersCatalog.searchItunesTracks(
                    query = trimmed,
                    genreLabel = genreTag ?: "Singer Hits",
                    fallbackArtKey = fallbackArtKey,
                    limit = 12
                )
            }

            // Full-length Audius tracks first, then Spotify catalog, then Deezer & iTunes for 100% singer coverage
            addUnique(audiusDef.await())
            addUnique(spotifyDef.await())
            addUnique(deezerDef.await())
            addUnique(itunesDef.await())
        }

        if (collected.size < 8) {
            addUnique(
                fetchInternetArchiveFullSongs(
                    query = trimmed,
                    genreLabel = genreTag ?: "Full Song",
                    fallbackArtKey = fallbackArtKey,
                    limit = 10
                )
            )
        }

        Result.success(collected.values.toList().take(limit))
    }

    /**
     * Searches ANY singer/artist worldwide across featured Indian/Global singers,
     * Spotify Web API (when connected), and Deezer Public API (real artist portraits).
     */
    suspend fun searchArtists(query: String, limit: Int = 14): Result<List<MusicArtist>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext Result.success(emptyList())

        val collected = LinkedHashMap<String, MusicArtist>()
        fun addArtist(artist: MusicArtist) {
            val key = artist.name.lowercase().trim()
            val existing = collected[key]
            if (existing == null) {
                collected[key] = artist
            } else {
                collected[key] = existing.copy(
                    imageUrl = existing.imageUrl.ifBlank { artist.imageUrl },
                    followersLabel = existing.followersLabel.ifBlank { artist.followersLabel },
                    deezerArtistId = existing.deezerArtistId ?: artist.deezerArtistId,
                    spotifyArtistId = existing.spotifyArtistId ?: artist.spotifyArtistId
                )
            }
        }

        coroutineScope {
            val spotifyDef = async { spotifyApi?.searchArtists(trimmed, limit = 10).orEmpty() }
            val deezerDef = async { SingersCatalog.searchDeezerArtists(trimmed, limit = 12) }

            SingersCatalog.featuredSingers
                .filter { it.name.contains(trimmed, ignoreCase = true) || it.category.contains(trimmed, ignoreCase = true) }
                .forEach { addArtist(it) }

            spotifyDef.await().forEach { addArtist(it) }
            deezerDef.await().forEach { addArtist(it) }
        }

        Result.success(collected.values.toList().take(limit))
    }

    /**
     * Loads a complete singer profile: portrait, All Songs (Audius full-length + Spotify + Deezer + iTunes),
     * Lo-Fi / Slowed+Reverb songs specifically for this singer, and Albums.
     */
    suspend fun fetchArtistProfile(artist: MusicArtist): Result<MusicArtist> = withContext(Dispatchers.IO) {
        val name = artist.name
        val allTracks = LinkedHashMap<String, TrackEntity>()
        val lofiTracks = LinkedHashMap<String, TrackEntity>()
        val albums = LinkedHashMap<String, MusicAlbum>()
        var enrichedArtist = artist

        fun mergeUnique(target: LinkedHashMap<String, TrackEntity>, list: List<TrackEntity>) {
            val seen = target.values.map { it.title.lowercase().trim() }.toHashSet()
            for (t in list) {
                if (seen.add(t.title.lowercase().trim())) {
                    target[t.id] = t
                }
            }
        }

        coroutineScope {
            val audiusAllDef = async { fetchAudiusSearch(name, artist.category.substringBefore("•").trim(), artist.localArtworkKey, 16) }
            val audiusLofiDef = async { fetchAudiusSearch("$name lofi slowed reverb", "Lo-Fi", "horizon", 16) }
            val audiusLofiAltDef = async { fetchAudiusSearch("$name lofi", "Lo-Fi", "horizon", 12) }
            val deezerArtistDef = async { SingersCatalog.fetchDeezerArtistTopTracks(artist, 25) }
            val deezerLofiDef = async { SingersCatalog.searchDeezerTracks("$name lofi", "Lo-Fi", "horizon", 12) }
            val itunesDef = async { SingersCatalog.searchItunesTracks(name, artist.category.substringBefore("•").trim(), artist.localArtworkKey, 12) }
            val spotifyAllDef = async { spotifyApi?.fetchArtistTopTracks(name, artist.spotifyArtistId, lofiOnly = false).orEmpty() }
            val spotifyLofiDef = async { spotifyApi?.fetchArtistTopTracks(name, artist.spotifyArtistId, lofiOnly = true).orEmpty() }
            val albumsDef = async { searchAlbums(name, artist.localArtworkKey, 8).getOrDefault(emptyList()) }

            val (dzArtist, dzTopTracks) = deezerArtistDef.await()
            enrichedArtist = dzArtist

            // All Songs: Full-length Audius + Spotify + Official Deezer top hits + iTunes India
            mergeUnique(allTracks, audiusAllDef.await())
            mergeUnique(allTracks, spotifyAllDef.await())
            mergeUnique(allTracks, dzTopTracks)
            mergeUnique(allTracks, itunesDef.await())

            // Lo-Fi Songs for this exact singer
            mergeUnique(lofiTracks, audiusLofiDef.await())
            mergeUnique(lofiTracks, audiusLofiAltDef.await())
            mergeUnique(lofiTracks, spotifyLofiDef.await())
            mergeUnique(lofiTracks, deezerLofiDef.await())

            albumsDef.await().forEach { albums.putIfAbsent(it.id, it) }
        }

        val finalArtist = enrichedArtist.copy(
            tracks = allTracks.values.toList(),
            lofiTracks = lofiTracks.values.toList(),
            albums = albums.values.toList()
        )
        Result.success(finalArtist)
    }

    /**
     * Resolves a real playable HTTPS audio stream for Spotify catalog tracks that don't carry
     * a direct Spotify preview_url (Spotify DRM-locks full audio), prioritizing full-length
     * Audius streams first and falling back to Deezer/iTunes.
     */
    suspend fun resolvePlayableStreamForTrack(track: TrackEntity): TrackEntity = withContext(Dispatchers.IO) {
        if (track.isOfflineAvailable || track.streamUrl.startsWith("https://")) {
            return@withContext track
        }
        val query = "${track.title} ${track.artist.substringBefore(',').trim()}"
        val audiusMatch = fetchAudiusSearch(query, track.genre, track.localArtworkKey, limit = 5).firstOrNull()
        if (audiusMatch != null && audiusMatch.streamUrl.startsWith("https://")) {
            return@withContext track.copy(
                streamUrl = audiusMatch.streamUrl,
                durationMs = audiusMatch.durationMs.coerceAtLeast(track.durationMs)
            )
        }
        val deezerMatch = SingersCatalog.searchDeezerTracks(query, track.genre, track.localArtworkKey, limit = 3).firstOrNull()
        if (deezerMatch != null && deezerMatch.streamUrl.startsWith("https://")) {
            return@withContext track.copy(streamUrl = deezerMatch.streamUrl)
        }
        val itunesMatch = SingersCatalog.searchItunesTracks(query, track.genre, track.localArtworkKey, limit = 3).firstOrNull()
        if (itunesMatch != null && itunesMatch.streamUrl.startsWith("https://")) {
            return@withContext track.copy(streamUrl = itunesMatch.streamUrl)
        }
        track
    }

    /**
     * Suggests fresh, rotating full-length songs across Hindi, Bhojpuri, Punjabi,
     * Phonk, and Hip-Hop so every tap discovers new music.
     */
    suspend fun fetchSuggestedNewMusic(
        seed: Int,
        vibeFilter: String? = null,
        excludeIds: Set<String> = emptySet()
    ): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        val rotationPools = listOf(
            listOf(
                Triple("new hindi bollywood", "Hindi", "solstice"),
                Triple("punjabi latest hits", "Punjabi", "solstice"),
                Triple("drift phonk 2025", "Phonk", "velvet"),
                Triple("bhojpuri new song", "Bhojpuri", "aurora"),
                Triple("indian hip hop rap", "Hip-Hop", "velvet")
            ),
            listOf(
                Triple("hindi lofi romantic", "Hindi", "horizon"),
                Triple("brazilian phonk bass", "Phonk", "velvet"),
                Triple("punjabi hip hop", "Punjabi", "solstice"),
                Triple("bhojpuri party", "Bhojpuri", "aurora"),
                Triple("trap hip hop beats", "Hip-Hop", "velvet")
            ),
            listOf(
                Triple("bollywood club mashup", "Hindi", "solstice"),
                Triple("aggressive phonk", "Phonk", "velvet"),
                Triple("punjabi car bass", "Punjabi", "solstice"),
                Triple("bhojpuri hits", "Bhojpuri", "aurora"),
                Triple("underground rap", "Hip-Hop", "velvet")
            )
        )

        val queries = if (!vibeFilter.isNullOrBlank() && vibeFilter != "All Mix") {
            when (vibeFilter) {
                "Bollywood" -> listOf(Triple("bollywood new song", "Bollywood", "solstice"), Triple("bollywood hits", "Bollywood", "solstice"))
                "South" -> listOf(Triple("anirudh tamil telugu hits", "South", "aurora"), Triple("sid sriram south hits", "South", "aurora"))
                "Superhit BGM" -> listOf(Triple("kgf vikram leo bgm", "Superhit BGM", "velvet"), Triple("mass south movie bgm", "Superhit BGM", "velvet"))
                "Lo-Fi" -> listOf(Triple("arijit singh lofi slowed", "Lo-Fi", "horizon"), Triple("hindi bollywood lofi slowed", "Lo-Fi", "horizon"))
                "Hindi" -> listOf(Triple("hindi new song", "Hindi", "solstice"), Triple("bollywood hits", "Hindi", "solstice"))
                "Bhojpuri" -> listOf(Triple("bhojpuri song", "Bhojpuri", "aurora"), Triple("bhojpuri dj", "Bhojpuri", "aurora"))
                "Punjabi" -> listOf(Triple("punjabi song", "Punjabi", "solstice"), Triple("punjabi bass", "Punjabi", "solstice"))
                "Phonk" -> listOf(Triple("phonk drift", "Phonk", "velvet"), Triple("phonk bass", "Phonk", "velvet"))
                "Hip-Hop" -> listOf(Triple("desi hip hop", "Hip-Hop", "velvet"), Triple("hip hop rap", "Hip-Hop", "velvet"))
                else -> listOf(Triple(vibeFilter, vibeFilter, "aurora"))
            }
        } else {
            rotationPools[Math.abs(seed) % rotationPools.size]
        }

        val collected = LinkedHashMap<String, TrackEntity>()
        val buckets = queries.map { (q, genre, art) ->
            fetchAudiusSearch(q, genre, art, limit = 6)
                .filterNot { it.id in excludeIds }
        }
        val maxLen = buckets.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxLen) {
            for (b in buckets) {
                val t = b.getOrNull(i) ?: continue
                collected[t.id] = t
            }
        }
        if (collected.isEmpty()) {
            // Fallback without exclude filter if user already browsed everything
            queries.forEach { (q, genre, art) ->
                fetchAudiusSearch(q, genre, art, limit = 5).forEach { collected[it.id] = it }
            }
        }
        Result.success(collected.values.toList())
    }

    private fun fetchAudiusTrendingAlbums(
        genreLabel: String,
        fallbackArtKey: String,
        limit: Int
    ): List<MusicAlbum> {
        val url = "$AUDIUS_BASE/playlists/trending?type=album&time=week&limit=$limit&app_name=$APP_NAME"
        return fetchAudiusAlbumsEndpoint(url, genreLabel, fallbackArtKey)
    }

    private fun fetchAudiusSearchAlbums(
        query: String,
        genreLabel: String,
        fallbackArtKey: String,
        limit: Int
    ): List<MusicAlbum> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "$AUDIUS_BASE/playlists/search?query=$encoded&type=album&limit=$limit&app_name=$APP_NAME"
        val albums = fetchAudiusAlbumsEndpoint(url, genreLabel, fallbackArtKey)
        if (albums.isNotEmpty()) return albums
        // Fallback to playlist search if strict type=album returns sparse regional results
        val fallbackUrl = "$AUDIUS_BASE/playlists/search?query=$encoded&limit=$limit&app_name=$APP_NAME"
        return fetchAudiusAlbumsEndpoint(fallbackUrl, genreLabel, fallbackArtKey)
    }

    private fun fetchAudiusAlbumsEndpoint(
        endpoint: String,
        genreLabel: String,
        fallbackArtKey: String
    ): List<MusicAlbum> {
        val body = httpGetText(endpoint) ?: return emptyList()
        return runCatching {
            val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
            val artKeys = listOf("aurora", "solstice", "velvet", "horizon")
            val baseIdx = artKeys.indexOf(fallbackArtKey).coerceAtLeast(0)
            val result = ArrayList<MusicAlbum>()

            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val title = obj.optString("playlist_name", "").trim()
                if (id.isEmpty() || title.isEmpty()) continue

                val userObj = obj.optJSONObject("user")
                val artist = userObj?.optString("name", "")?.trim()
                    ?.ifBlank { userObj.optString("handle", "Independent Artist") }
                    ?: "Independent Artist"

                val artworkObj = obj.optJSONObject("artwork")
                val artUrl = (artworkObj?.optString("480x480", "")
                    ?.ifBlank { artworkObj.optString("150x150", "") }
                    ?: "").replace("http://", "https://")

                val trackCount = obj.optInt("track_count", 0)
                val totalDurationSec = obj.optLong("total_duration", 0L)
                val embeddedTracks = obj.optJSONArray("tracks")?.let { arr ->
                    parseAudiusTracks(arr, genreLabel, artKeys[(baseIdx + i) % artKeys.size], forcedAlbumTitle = title)
                }.orEmpty()

                val effectiveCount = if (embeddedTracks.isNotEmpty()) embeddedTracks.size else trackCount
                if (effectiveCount <= 0) continue

                val durationMs = when {
                    embeddedTracks.isNotEmpty() -> embeddedTracks.sumOf { it.durationMs }
                    totalDurationSec > 0L -> totalDurationSec * 1000L
                    else -> 0L
                }

                result.add(
                    MusicAlbum(
                        id = "audius_album_$id",
                        title = title,
                        artist = artist,
                        genre = genreLabel,
                        artworkUrl = artUrl.ifBlank { embeddedTracks.firstOrNull()?.artworkUrl.orEmpty() },
                        localArtworkKey = artKeys[(baseIdx + i) % artKeys.size],
                        tracks = embeddedTracks,
                        expectedTrackCount = effectiveCount,
                        totalDurationMs = durationMs
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    private fun fetchInternetArchiveAlbums(
        query: String,
        genreLabel: String,
        fallbackArtKey: String,
        limit: Int
    ): List<MusicAlbum> {
        val searchExpr = URLEncoder.encode("mediatype:audio AND ($query)", "UTF-8")
        val searchUrl =
            "https://archive.org/advancedsearch.php?q=$searchExpr&fl[]=identifier&fl[]=title&fl[]=creator&rows=${limit.coerceAtMost(5)}&output=json"
        val body = httpGetText(searchUrl) ?: return emptyList()

        return runCatching {
            val docs = JSONObject(body)
                .optJSONObject("response")
                ?.optJSONArray("docs") ?: return@runCatching emptyList()
            val artKeys = listOf("aurora", "solstice", "velvet", "horizon")
            val baseIdx = artKeys.indexOf(fallbackArtKey).coerceAtLeast(0)
            val now = System.currentTimeMillis()
            val albums = ArrayList<MusicAlbum>()

            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val identifier = doc.optString("identifier", "").trim()
                if (identifier.isEmpty()) continue
                val albumTitle = doc.optString("title", identifier).trim()
                val creator = doc.optString("creator", genreLabel).trim().ifBlank { genreLabel }
                val artKey = artKeys[(baseIdx + i) % artKeys.size]
                val artUrl = "https://archive.org/services/img/$identifier"

                val metaJson = httpGetText("https://archive.org/metadata/$identifier/files") ?: continue
                val files = JSONObject(metaJson).optJSONArray("result") ?: continue

                val albumTracks = ArrayList<TrackEntity>()
                for (f in 0 until files.length()) {
                    val fileObj = files.optJSONObject(f) ?: continue
                    val name = fileObj.optString("name", "")
                    if (!name.endsWith(".mp3", ignoreCase = true)) continue

                    val durationSec = parseArchiveDurationSeconds(fileObj.optString("length", ""))
                    if (durationSec in 1L until MIN_FULL_SONG_SECONDS) continue

                    val trackTitle = fileObj.optString("title", "").trim()
                        .ifBlank { name.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim() }
                        .ifBlank { albumTitle }
                    val trackArtist = fileObj.optString("artist", "").trim()
                        .ifBlank { fileObj.optString("creator", "").trim() }
                        .ifBlank { creator }

                    val encodedFileName = name.split("/")
                        .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
                    val streamUrl = "https://archive.org/download/$identifier/$encodedFileName"
                    val safeId = "ia_${identifier}_${name.hashCode().toUInt()}"

                    albumTracks.add(
                        TrackEntity(
                            id = safeId,
                            title = trackTitle,
                            artist = trackArtist,
                            album = albumTitle,
                            genre = genreLabel,
                            durationMs = if (durationSec > 0L) durationSec * 1000L else 210_000L,
                            streamUrl = streamUrl,
                            artworkUrl = artUrl,
                            localArtworkKey = artKey,
                            sourceType = TrackSourceType.LATEST_LIVE,
                            addedAt = now - albumTracks.size
                        )
                    )
                    if (albumTracks.size >= 14) break
                }

                if (albumTracks.size >= 2) {
                    albums.add(
                        MusicAlbum(
                            id = "ia_album_$identifier",
                            title = albumTitle,
                            artist = creator,
                            genre = genreLabel,
                            artworkUrl = artUrl,
                            localArtworkKey = artKey,
                            tracks = albumTracks
                        )
                    )
                }
            }
            albums
        }.getOrDefault(emptyList())
    }

    private fun buildGroupedAlbumsFromTracks(
        tracks: List<TrackEntity>,
        genreLabel: String,
        fallbackArtKey: String
    ): List<MusicAlbum> {
        val artKeys = listOf("aurora", "solstice", "velvet", "horizon")
        val baseIdx = artKeys.indexOf(fallbackArtKey).coerceAtLeast(0)
        val result = ArrayList<MusicAlbum>()

        // Group tracks by artist when an artist has 2+ tracks
        val byArtist = tracks.groupBy { it.artist }.filter { it.value.size >= 2 }
        byArtist.entries.take(3).forEachIndexed { idx, (artist, artistTracks) ->
            result.add(
                MusicAlbum(
                    id = "mix_artist_${artist.lowercase().hashCode().toUInt()}",
                    title = "$artist — Full Album Mix",
                    artist = artist,
                    genre = genreLabel,
                    artworkUrl = artistTracks.first().artworkUrl,
                    localArtworkKey = artKeys[(baseIdx + idx) % artKeys.size],
                    tracks = artistTracks
                )
            )
        }

        // Always include a curated full-timing collection album for the active category
        if (tracks.isNotEmpty()) {
            val chunk = tracks.take(8)
            result.add(
                MusicAlbum(
                    id = "mix_category_${genreLabel.lowercase()}",
                    title = "$genreLabel Latest Album",
                    artist = chunk.map { it.artist }.distinct().take(2).joinToString(", "),
                    genre = genreLabel,
                    artworkUrl = chunk.first().artworkUrl,
                    localArtworkKey = fallbackArtKey,
                    tracks = chunk
                )
            )
        }
        return result
    }

    private fun fetchAudiusTrending(
        genre: String?,
        genreLabel: String,
        fallbackArtKey: String,
        limit: Int,
        time: String = "week"
    ): List<TrackEntity> {
        val genreParam = if (!genre.isNullOrBlank()) {
            "&genre=${URLEncoder.encode(genre, "UTF-8")}"
        } else ""
        val url = "$AUDIUS_BASE/tracks/trending?time=$time&limit=$limit$genreParam&app_name=$APP_NAME"
        return fetchAudiusEndpoint(url, genreLabel, fallbackArtKey)
    }

    private fun fetchAudiusSearch(
        query: String,
        genreLabel: String?,
        fallbackArtKey: String,
        limit: Int
    ): List<TrackEntity> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "$AUDIUS_BASE/tracks/search?query=$encoded&limit=$limit&app_name=$APP_NAME"
        return fetchAudiusEndpoint(url, genreLabel, fallbackArtKey)
    }

    private fun fetchAudiusEndpoint(
        endpoint: String,
        genreLabel: String?,
        fallbackArtKey: String,
        forcedAlbumTitle: String? = null
    ): List<TrackEntity> {
        val body = httpGetText(endpoint) ?: return emptyList()
        return runCatching {
            val root = JSONObject(body)
            val data = root.optJSONArray("data") ?: JSONArray()
            parseAudiusTracks(data, genreLabel, fallbackArtKey, forcedAlbumTitle)
        }.getOrDefault(emptyList())
    }

    private fun parseAudiusTracks(
        data: JSONArray,
        genreLabel: String?,
        fallbackArtKey: String,
        forcedAlbumTitle: String? = null
    ): List<TrackEntity> {
        val artKeys = listOf("aurora", "solstice", "velvet", "horizon")
        val baseKeyIdx = artKeys.indexOf(fallbackArtKey).coerceAtLeast(0)
        val now = System.currentTimeMillis()
        val list = ArrayList<TrackEntity>(data.length())

        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val isStreamable = obj.optBoolean("is_streamable", true)
            if (!isStreamable) continue

            val trackId = obj.optString("id", "").trim()
            val title = obj.optString("title", "").trim()
            val durationSec = obj.optLong("duration", 0L)
            if (trackId.isEmpty() || title.isEmpty() || durationSec < MIN_FULL_SONG_SECONDS) continue

            val userObj = obj.optJSONObject("user")
            val artist = userObj?.optString("name", "")?.trim()
                ?.ifBlank { userObj.optString("handle", "Independent Artist") }
                ?: "Independent Artist"

            val artworkObj = obj.optJSONObject("artwork")
            val artUrl = (artworkObj?.optString("480x480", "")
                ?.ifBlank { artworkObj.optString("150x150", "") }
                ?: "").replace("http://", "https://")

            val apiGenre = obj.optString("genre", "").trim()
            val resolvedGenre = genreLabel ?: apiGenre.ifBlank { "Full Song" }
            val resolvedAlbum = forcedAlbumTitle?.takeIf { it.isNotBlank() }
                ?: obj.optString("album", "").trim().takeIf { it.isNotBlank() }
                ?: "$resolvedGenre Hits"
            val streamUrl = "$AUDIUS_BASE/tracks/$trackId/stream?app_name=$APP_NAME"

            list.add(
                TrackEntity(
                    id = "audius_$trackId",
                    title = title,
                    artist = artist,
                    album = resolvedAlbum,
                    genre = resolvedGenre,
                    durationMs = durationSec * 1000L,
                    streamUrl = streamUrl,
                    artworkUrl = artUrl,
                    localArtworkKey = artKeys[(baseKeyIdx + i) % artKeys.size],
                    sourceType = TrackSourceType.LATEST_LIVE,
                    addedAt = now - i
                )
            )
        }
        return list
    }

    private fun fetchInternetArchiveFullSongs(
        query: String,
        genreLabel: String,
        fallbackArtKey: String,
        limit: Int
    ): List<TrackEntity> {
        val searchExpr = URLEncoder.encode("mediatype:audio AND ($query)", "UTF-8")
        val searchUrl =
            "https://archive.org/advancedsearch.php?q=$searchExpr&fl[]=identifier&fl[]=title&fl[]=creator&rows=${limit.coerceAtMost(8)}&output=json"
        val body = httpGetText(searchUrl) ?: return emptyList()

        return runCatching {
            val docs = JSONObject(body)
                .optJSONObject("response")
                ?.optJSONArray("docs") ?: return@runCatching emptyList()

            val artKeys = listOf("aurora", "solstice", "velvet", "horizon")
            val baseKeyIdx = artKeys.indexOf(fallbackArtKey).coerceAtLeast(0)
            val now = System.currentTimeMillis()
            val tracks = ArrayList<TrackEntity>()

            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val identifier = doc.optString("identifier", "").trim()
                if (identifier.isEmpty()) continue
                val fallbackTitle = doc.optString("title", identifier).trim()
                val creator = doc.optString("creator", genreLabel).trim().ifBlank { genreLabel }

                val metaJson = httpGetText("https://archive.org/metadata/$identifier/files") ?: continue
                val files = JSONObject(metaJson).optJSONArray("result") ?: continue

                for (f in 0 until files.length()) {
                    val fileObj = files.optJSONObject(f) ?: continue
                    val name = fileObj.optString("name", "")
                    if (!name.endsWith(".mp3", ignoreCase = true)) continue

                    val durationSec = parseArchiveDurationSeconds(fileObj.optString("length", ""))
                    if (durationSec in 1L until MIN_FULL_SONG_SECONDS) continue

                    val trackTitle = fileObj.optString("title", "").trim()
                        .ifBlank { name.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim() }
                        .ifBlank { fallbackTitle }
                    val trackArtist = fileObj.optString("artist", "").trim()
                        .ifBlank { fileObj.optString("creator", "").trim() }
                        .ifBlank { creator }

                    val encodedFileName = name.split("/")
                        .joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
                    val streamUrl = "https://archive.org/download/$identifier/$encodedFileName"
                    val safeId = "ia_${identifier}_${name.hashCode().toUInt()}"

                    tracks.add(
                        TrackEntity(
                            id = safeId,
                            title = trackTitle,
                            artist = trackArtist,
                            album = fallbackTitle,
                            genre = genreLabel,
                            durationMs = if (durationSec > 0L) durationSec * 1000L else 210_000L,
                            streamUrl = streamUrl,
                            artworkUrl = "https://archive.org/services/img/$identifier",
                            localArtworkKey = artKeys[(baseKeyIdx + tracks.size) % artKeys.size],
                            sourceType = TrackSourceType.LATEST_LIVE,
                            addedAt = now - tracks.size
                        )
                    )
                    if (tracks.size >= limit) return@runCatching tracks
                    break
                }
            }
            tracks
        }.getOrDefault(emptyList())
    }

    private fun parseArchiveDurationSeconds(raw: String): Long {
        val clean = raw.trim()
        if (clean.isEmpty()) return 0L
        clean.toDoubleOrNull()?.let { return it.toLong() }
        val parts = clean.split(":").mapNotNull { it.toDoubleOrNull()?.toLong() }
        return when (parts.size) {
            2 -> parts[0] * 60L + parts[1]
            3 -> parts[0] * 3600L + parts[1] * 60L + parts[2]
            else -> 0L
        }
    }

    private fun httpGetText(endpoint: String): String? {
        var currentUrl = endpoint
        repeat(4) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 9_000
                    readTimeout = 12_000
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "AuraPlay/1.0 Android")
                }
                val code = connection.responseCode
                if (code in 301..308) {
                    val location = connection.getHeaderField("Location") ?: return null
                    if (!location.startsWith("https://")) return null
                    currentUrl = location
                } else if (code in 200..299) {
                    return connection.inputStream.bufferedReader().use { it.readText() }
                } else {
                    return null
                }
            } catch (_: Exception) {
                return null
            } finally {
                connection?.disconnect()
            }
        }
        return null
    }
}
