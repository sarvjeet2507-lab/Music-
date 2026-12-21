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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object CurrentMonthCatalogInfo {
    private val decemberWordRegex = Regex("""\b(december|dec)\b""", RegexOption.IGNORE_CASE)

    val year: Int
        get() = Calendar.getInstance().get(Calendar.YEAR)

    val monthNumber: Int
        get() = Calendar.getInstance().get(Calendar.MONTH) + 1

    val yearMonthPrefix: String
        get() = String.format(Locale.US, "%04d-%02d", year, monthNumber)

    val monthFull: String
        get() = SimpleDateFormat("MMMM", Locale.US).format(Calendar.getInstance().time)

    val monthShort: String
        get() = SimpleDateFormat("MMM", Locale.US).format(Calendar.getInstance().time)

    val monthQueryFull: String
        get() = if (monthNumber == 12) "trending" else monthFull.lowercase(Locale.US)

    val monthQueryShort: String
        get() = if (monthNumber == 12) "latest" else monthShort.lowercase(Locale.US)

    val monthYearShort: String
        get() = "$monthShort $year"

    val monthYearFull: String
        get() = "$monthFull $year"

    fun isDecemberSong(track: TrackEntity): Boolean {
        val text = "${track.title} ${track.album}"
        if (decemberWordRegex.containsMatchIn(text)) return true
        return text.contains("दिसंबर") || text.contains("दिसम्बर")
    }
}

enum class SongEra(val label: String, val shortLabel: String) {
    ALL("All Era (1950s–2026)", "All Era"),
    NEW("2025–2026 Hits", "2026 New"),
    RETRO_2000S("2000s–2010s", "2000s"),
    OLD("1950s–90s Gold", "50s–90s")
}

enum class MusicCategory(
    val label: String,
    val primaryQuery: String,
    val secondaryQuery: String,
    val audiusGenre: String?,
    val fallbackArtKey: String,
    val supportsEraFilter: Boolean = false
) {
    ALL_SONGS("All Songs", "hindi bollywood punjabi bhojpuri haryanvi song 2026", "all hit songs india global", null, "aurora", supportsEraFilter = true),
    HINDI("Hindi", "new hindi bollywood song 2026", "hindi hit song", null, "solstice", supportsEraFilter = true),
    LATEST_HITS("New & Trending", "new hindi bollywood song 2026", "viral trending songs india 2026", null, "aurora"),
    BHOJPURI("Bhojpuri", "bhojpuri hit song 2026", "pawan singh khesari lal bhojpuri", null, "aurora", supportsEraFilter = true),
    PUNJABI("Punjabi", "punjabi hit song 2026", "diljit sidhu karan aujla punjabi", null, "solstice", supportsEraFilter = true),
    HARYANVI("Haryanvi", "haryanvi hit song 2026", "masoom sharma sapna choudhary haryanvi", null, "velvet", supportsEraFilter = true),
    BOLLYWOOD("Bollywood", "bollywood song 2026", "bollywood evergreen hits", null, "solstice", supportsEraFilter = true),
    SOUTH_SONGS("South Songs", "south indian tamil telugu hit song 2026", "anirudh tamil telugu song", null, "aurora", supportsEraFilter = true),
    ROMANTIC("Romantic", "hindi romantic love song 2026", "evergreen romantic bollywood hits", null, "solstice", supportsEraFilter = true),
    SAD_HEARTBREAK("Sad & Soul", "hindi sad heartbreak song 2026", "emotional soulful bollywood hits", null, "horizon", supportsEraFilter = true),
    PARTY_DJ("Party & DJ", "party dj dance bollywood punjabi 2026", "club wedding dj remix hits", null, "velvet", supportsEraFilter = true),
    GHAZAL_RETRO("Ghazal & Retro", "jagjit singh pankaj udhas ghazal", "mehdi hassan old retro classic", null, "horizon"),
    SUPERHIT_BGM("Superhit BGM", "kgf vikram leo mass bgm theme 2026", "south movie mass bgm", null, "velvet"),
    LOFI_ALL("Lo-Fi Singers", "arijit singh lofi slowed reverb", "hindi lofi slowed reverb", null, "horizon"),
    ENGLISH_GLOBAL("English & Global", "english pop hits 2026", "top global pop rock edm hits", null, "aurora", supportsEraFilter = true),
    REGIONAL_MIX("Regional India", "marathi gujarati rajasthani bengali hit song", "pahadi odia assamese folk hits", null, "solstice", supportsEraFilter = true),
    WORKOUT_GYM("Gym & Boost", "gym workout motivation pump song 2026", "high energy rap phonk workout", null, "velvet"),
    PHONK("Phonk", "phonk drift bass 2026", "brazilian phonk", null, "velvet"),
    HIP_HOP("Hip-Hop", "desi hip hop rap 2026", "indian global hip hop rap", "Hip-Hop/Rap", "velvet"),
    CHILL("Lo-Fi & Chill", "lofi hindi chill 2026", "chill acoustic beats", null, "horizon"),
    FULL_MIXES("Full Mixes", "", "", null, "aurora"),
    OLD_HINDI("50s–90s Gold", "old hindi 50s 60s 70s 80s 90s classic", "kishore kumar lata mangeshkar rafi mukesh", null, "horizon", supportsEraFilter = false)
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
    @Volatile
    private var cachedNetflixDeewana: TrackEntity? = null

    @Volatile
    private var netflixDeewanaCheckedAtMs: Long = 0L

    companion object {
        private const val AUDIUS_BASE = "https://api.audius.co/v1"
        private const val APP_NAME = "AuraPlay"
        private const val MIN_FULL_SONG_SECONDS = 60
        private const val TEXT_CACHE_TTL_MS = 5 * 60_000L
        private const val MAX_TEXT_CACHE_ENTRIES = 36
        const val LOFI_VERSION_ID_PREFIX = "lofi_ver_"

        @Volatile
        var preferLowBandwidth: Boolean = false

        private val textResponseCache = ConcurrentHashMap<String, Pair<Long, String>>()

        fun isFullLengthPlayableTrack(track: TrackEntity): Boolean {
            if (track.isOfflineAvailable) return true
            val rawId = track.id.removePrefix(LOFI_VERSION_ID_PREFIX)
            if (rawId.startsWith("dz_") || rawId.startsWith("itunes_")) return false
            val url = track.streamUrl.lowercase()
            if (url.contains("cdns-preview") ||
                url.contains("audio-ssl.itunes.apple.com") ||
                url.contains("mzstatic.com") ||
                url.contains("p.scdn.co/mp3-preview")
            ) {
                return false
            }
            return track.durationMs >= MIN_FULL_SONG_SECONDS * 1000L
        }

        fun isLofiStyledTrack(track: TrackEntity): Boolean {
            if (track.id.startsWith(LOFI_VERSION_ID_PREFIX)) return true
            val combined = "${track.title} ${track.album} ${track.genre}".lowercase()
            return combined.contains("lofi") ||
                combined.contains("lo-fi") ||
                combined.contains("slowed") ||
                combined.contains("reverb") ||
                combined.contains("chill mix") ||
                combined.contains("unplugged")
        }

        fun lofiBaseTitleKey(title: String): String {
            return title.lowercase()
                .replace(Regex("\\([^)]*\\)|\\[[^]]*]"), " ")
                .replace(Regex("\\b(lo-?fi|slowed|reverb|reverbs|remix|version|mix|chill|unplugged|audio|official|song|full)\\b"), " ")
                .replace(Regex("[^a-z0-9]+"), " ")
                .trim()
        }

        fun toLofiVersionTrack(track: TrackEntity): TrackEntity {
            if (track.id.startsWith(LOFI_VERSION_ID_PREFIX)) return track
            val baseTitle = track.title.trim()
            val lofiTitle = if (baseTitle.contains("lo-fi", ignoreCase = true) ||
                baseTitle.contains("lofi", ignoreCase = true) ||
                baseTitle.contains("slowed", ignoreCase = true)
            ) {
                baseTitle
            } else {
                "$baseTitle (Lo-Fi Version)"
            }
            val lofiAlbum = when {
                track.album.isBlank() -> "Lo-Fi Version"
                track.album.contains("Lo-Fi", ignoreCase = true) -> track.album
                else -> "${track.album} • Lo-Fi"
            }
            return track.copy(
                id = "${LOFI_VERSION_ID_PREFIX}${track.id}",
                title = lofiTitle,
                album = lofiAlbum,
                genre = "Lo-Fi",
                localFilePath = null,
                isFavorite = false
            )
        }
    }

    suspend fun fetchCategoryTracks(
        category: MusicCategory,
        limit: Int = 60,
        refreshSeed: Int = 0,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet(),
        era: SongEra = SongEra.ALL,
        page: Int = 1,
        strictExclude: Boolean = false
    ): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        if (category == MusicCategory.FULL_MIXES) {
            return@withContext Result.success(emptyList())
        }

        val rawBatch = ArrayList<TrackEntity>(limit * 2)
        val effectiveEra = if (category == MusicCategory.OLD_HINDI) SongEra.OLD else era
        val pool = queryPoolForCategory(category, effectiveEra)
        val baseIndex = Math.abs(refreshSeed + (page - 1) * 2) % pool.size
        val nextIndex = (baseIndex + 1) % pool.size
        val primaryQ = pool[baseIndex].first
        val secondaryQ = pool[baseIndex].second
        val tertiaryQ = pool[nextIndex].first
        val quaternaryQ = pool[nextIndex].second
        val saavnPage = ((page - 1) / pool.size) + 1

        val displayGenre = when {
            category == MusicCategory.OLD_HINDI -> "50s–90s Gold"
            category.supportsEraFilter && effectiveEra == SongEra.OLD -> "50s–90s ${category.label}"
            category.supportsEraFilter && effectiveEra == SongEra.RETRO_2000S -> "2000s ${category.label}"
            category.supportsEraFilter && effectiveEra == SongEra.NEW -> "2026 ${category.label}"
            else -> category.label
        }

        val shouldIncludeNetflixDeewana = page == 1 &&
            !strictExclude &&
            (effectiveEra == SongEra.ALL || effectiveEra == SongEra.NEW) &&
            category in setOf(
                MusicCategory.LATEST_HITS,
                MusicCategory.ALL_SONGS,
                MusicCategory.HINDI,
                MusicCategory.ROMANTIC,
                MusicCategory.BOLLYWOOD
            )

        val isWeakSignal = preferLowBandwidth || SaavnCatalogApi.preferLowBandwidth
        var featuredDeewana: TrackEntity? = null
        coroutineScope {
            val featuredDeewanaDef = if (shouldIncludeNetflixDeewana && (!isWeakSignal || cachedNetflixDeewana != null)) {
                async { fetchNetflixDeewanaTrack() }
            } else null

            when {
            isWeakSignal -> {
                // Weak / 1-bar signal fast path: limit concurrent requests to 2 lightweight endpoints
                // so cellular bandwidth isn't choked by 6-7 simultaneous sockets.
                when (category) {
                    MusicCategory.PHONK -> {
                        val a1 = async { fetchAudiusSearch(query = primaryQ, genreLabel = "Phonk", fallbackArtKey = category.fallbackArtKey, limit = 18) }
                        val s1 = async { SaavnCatalogApi.searchSongs(primaryQ, genreLabel = "Phonk", fallbackArtKey = category.fallbackArtKey, limit = 16, page = saavnPage) }
                        rawBatch.addAll(interleaveLists(listOf(a1.await(), s1.await())))
                    }
                    MusicCategory.HIP_HOP -> {
                        val s1 = async { SaavnCatalogApi.searchSongs(primaryQ, "Hip-Hop", category.fallbackArtKey, limit = 22, page = saavnPage) }
                        val a1 = async { fetchAudiusTrending(genre = "Hip-Hop/Rap", genreLabel = "Hip-Hop", fallbackArtKey = category.fallbackArtKey, limit = 16) }
                        rawBatch.addAll(interleaveLists(listOf(s1.await(), a1.await())))
                    }
                    MusicCategory.CHILL -> {
                        val s1 = async { SaavnCatalogApi.searchSongs(primaryQ, "Chill", category.fallbackArtKey, limit = 20, page = saavnPage) }
                        val a1 = async { fetchAudiusSearch(query = primaryQ, genreLabel = "Chill", fallbackArtKey = category.fallbackArtKey, limit = 16) }
                        rawBatch.addAll(interleaveLists(listOf(s1.await(), a1.await())))
                    }
                    else -> {
                        val s1 = async { SaavnCatalogApi.searchSongsWithMeta(primaryQ, displayGenre, category.fallbackArtKey, limit = 24, page = saavnPage) }
                        val s2 = async { SaavnCatalogApi.searchSongsWithMeta(secondaryQ, displayGenre, category.fallbackArtKey, limit = 20, page = saavnPage) }
                        val combined = if (effectiveEra == SongEra.NEW || category == MusicCategory.LATEST_HITS) {
                            rankMonthMetaTracks(interleaveMetaLists(listOf(s1.await(), s2.await())))
                        } else {
                            interleaveLists(listOf(s1.await().map { it.track }, s2.await().map { it.track }))
                        }
                        rawBatch.addAll(combined)
                    }
                }
            }
            category == MusicCategory.LATEST_HITS -> {
                val timeWindow = when (Math.abs(refreshSeed + page) % 3) {
                    1 -> "month"
                    2 -> "allTime"
                    else -> "week"
                }
                coroutineScope {
                    val s1 = async { SaavnCatalogApi.searchSongsWithMeta(primaryQ, "New & Trending", category.fallbackArtKey, limit = 30, page = saavnPage) }
                    val s2 = async { SaavnCatalogApi.searchSongsWithMeta(secondaryQ, "New & Trending", category.fallbackArtKey, limit = 30, page = saavnPage) }
                    val s3 = async { SaavnCatalogApi.searchSongsWithMeta(tertiaryQ, "New & Trending", category.fallbackArtKey, limit = 25, page = saavnPage) }
                    val s4 = async { SaavnCatalogApi.searchSongsWithMeta(quaternaryQ, "New & Trending", category.fallbackArtKey, limit = 25, page = saavnPage) }
                    val a1 = async { fetchAudiusTrending(genre = null, genreLabel = "Trending", fallbackArtKey = category.fallbackArtKey, limit = 24, time = timeWindow) }
                    val sp = async { spotifyApi?.searchTracks(primaryQ, limit = 15).orEmpty() }
                    val rankedSaavn = rankMonthMetaTracks(
                        interleaveMetaLists(listOf(s1.await(), s2.await(), s3.await(), s4.await()))
                    )
                    rawBatch.addAll(interleaveLists(listOf(rankedSaavn, a1.await(), sp.await())))
                }
            }

            category == MusicCategory.HIP_HOP -> {
                coroutineScope {
                    val s1 = async { SaavnCatalogApi.searchSongs(primaryQ, "Hip-Hop", category.fallbackArtKey, limit = 30, page = saavnPage) }
                    val s2 = async { SaavnCatalogApi.searchSongs(secondaryQ, "Hip-Hop", category.fallbackArtKey, limit = 25, page = saavnPage) }
                    val s3 = async { SaavnCatalogApi.searchSongs(tertiaryQ, "Hip-Hop", category.fallbackArtKey, limit = 20, page = saavnPage) }
                    val a1 = async { fetchAudiusTrending(genre = "Hip-Hop/Rap", genreLabel = "Hip-Hop", fallbackArtKey = category.fallbackArtKey, limit = 25) }
                    rawBatch.addAll(interleaveLists(listOf(s1.await(), s2.await(), s3.await(), a1.await())))
                }
            }

            category in setOf(
                MusicCategory.ALL_SONGS,
                MusicCategory.HINDI,
                MusicCategory.OLD_HINDI,
                MusicCategory.BOLLYWOOD,
                MusicCategory.BHOJPURI,
                MusicCategory.PUNJABI,
                MusicCategory.HARYANVI,
                MusicCategory.SOUTH_SONGS,
                MusicCategory.ROMANTIC,
                MusicCategory.SAD_HEARTBREAK,
                MusicCategory.PARTY_DJ,
                MusicCategory.GHAZAL_RETRO,
                MusicCategory.ENGLISH_GLOBAL,
                MusicCategory.REGIONAL_MIX,
                MusicCategory.WORKOUT_GYM
            ) -> {
                coroutineScope {
                    if (effectiveEra == SongEra.NEW) {
                        val saavn1 = async {
                            SaavnCatalogApi.searchSongsWithMeta(primaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 35, page = saavnPage)
                        }
                        val saavn2 = async {
                            SaavnCatalogApi.searchSongsWithMeta(secondaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 30, page = saavnPage)
                        }
                        val saavn3 = async {
                            SaavnCatalogApi.searchSongsWithMeta(tertiaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 25, page = saavnPage)
                        }
                        val saavn4 = async {
                            SaavnCatalogApi.searchSongsWithMeta(quaternaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 20, page = saavnPage)
                        }
                        val audiusPrimary = async {
                            fetchAudiusSearch(query = primaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 16)
                        }
                        val spotifyDef = async {
                            spotifyApi?.searchTracks(primaryQ, limit = 15).orEmpty()
                        }

                        val rankedSaavn = rankMonthMetaTracks(
                            interleaveMetaLists(listOf(saavn1.await(), saavn2.await(), saavn3.await(), saavn4.await()))
                        )
                        rawBatch.addAll(rankedSaavn)
                        rawBatch.addAll(audiusPrimary.await())
                        rawBatch.addAll(spotifyDef.await())
                    } else {
                        val saavn1 = async {
                            SaavnCatalogApi.searchSongs(primaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 35, page = saavnPage)
                        }
                        val saavn2 = async {
                            SaavnCatalogApi.searchSongs(secondaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 30, page = saavnPage)
                        }
                        val saavn3 = async {
                            SaavnCatalogApi.searchSongs(tertiaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 25, page = saavnPage)
                        }
                        val saavn4 = async {
                            SaavnCatalogApi.searchSongs(quaternaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 20, page = saavnPage)
                        }
                        val audiusPrimary = async {
                            fetchAudiusSearch(query = primaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 16)
                        }
                        val spotifyDef = async {
                            spotifyApi?.searchTracks(primaryQ, limit = 15).orEmpty()
                        }

                        // Interleave across all 4 queries so every language/era has deep, diverse, non-repeating hits
                        rawBatch.addAll(interleaveLists(listOf(saavn1.await(), saavn2.await(), saavn3.await(), saavn4.await())))
                        rawBatch.addAll(audiusPrimary.await())
                        rawBatch.addAll(spotifyDef.await())
                    }
                }
                if (rawBatch.size < 14) {
                    rawBatch.addAll(fetchAudiusSearch(query = secondaryQ, genreLabel = displayGenre, fallbackArtKey = category.fallbackArtKey, limit = 18))
                }
                if (rawBatch.size < 12) {
                    rawBatch.addAll(
                        fetchInternetArchiveFullSongs(
                            query = primaryQ,
                            genreLabel = displayGenre,
                            fallbackArtKey = category.fallbackArtKey,
                            limit = 12
                        )
                    )
                }
            }

            category == MusicCategory.PHONK -> {
                coroutineScope {
                    val a1 = async { fetchAudiusSearch(query = primaryQ, genreLabel = "Phonk", fallbackArtKey = category.fallbackArtKey, limit = 28) }
                    val a2 = async { fetchAudiusSearch(query = secondaryQ, genreLabel = "Phonk", fallbackArtKey = category.fallbackArtKey, limit = 25) }
                    val a3 = async { fetchAudiusSearch(query = tertiaryQ, genreLabel = "Phonk", fallbackArtKey = category.fallbackArtKey, limit = 22) }
                    val s1 = async { SaavnCatalogApi.searchSongs(primaryQ, genreLabel = "Phonk", fallbackArtKey = category.fallbackArtKey, limit = 20, page = saavnPage) }
                    rawBatch.addAll(interleaveLists(listOf(a1.await(), a2.await(), a3.await(), s1.await())))
                }
            }

            category == MusicCategory.SUPERHIT_BGM -> {
                coroutineScope {
                    val s1 = async { SaavnCatalogApi.searchSongs(primaryQ, genreLabel = "Superhit BGM", fallbackArtKey = category.fallbackArtKey, limit = 30, page = saavnPage) }
                    val s2 = async { SaavnCatalogApi.searchSongs(secondaryQ, genreLabel = "Superhit BGM", fallbackArtKey = category.fallbackArtKey, limit = 25, page = saavnPage) }
                    val s3 = async { SaavnCatalogApi.searchSongs(tertiaryQ, genreLabel = "Superhit BGM", fallbackArtKey = category.fallbackArtKey, limit = 20, page = saavnPage) }
                    val a1 = async { fetchAudiusSearch(query = primaryQ, genreLabel = "Superhit BGM", fallbackArtKey = category.fallbackArtKey, limit = 22) }
                    val a2 = async { fetchAudiusSearch(query = secondaryQ, genreLabel = "Superhit BGM", fallbackArtKey = category.fallbackArtKey, limit = 18) }
                    rawBatch.addAll(interleaveLists(listOf(s1.await(), s2.await(), s3.await(), a1.await(), a2.await())))
                }
            }

            category == MusicCategory.LOFI_ALL -> {
                coroutineScope {
                    val s1 = async { SaavnCatalogApi.searchSongs(primaryQ, genreLabel = "Lo-Fi", fallbackArtKey = category.fallbackArtKey, limit = 30, page = saavnPage) }
                    val s2 = async { SaavnCatalogApi.searchSongs(secondaryQ, genreLabel = "Lo-Fi", fallbackArtKey = category.fallbackArtKey, limit = 25, page = saavnPage) }
                    val s3 = async { SaavnCatalogApi.searchSongs(tertiaryQ, genreLabel = "Lo-Fi", fallbackArtKey = category.fallbackArtKey, limit = 20, page = saavnPage) }
                    val a1 = async { fetchAudiusSearch(query = primaryQ, genreLabel = "Lo-Fi", fallbackArtKey = category.fallbackArtKey, limit = 22) }
                    val a2 = async { fetchAudiusSearch(query = secondaryQ, genreLabel = "Lo-Fi", fallbackArtKey = category.fallbackArtKey, limit = 18) }
                    rawBatch.addAll(interleaveLists(listOf(s1.await(), s2.await(), s3.await(), a1.await(), a2.await())))
                }
            }

            else -> {
                coroutineScope {
                    val s1 = async { SaavnCatalogApi.searchSongs(primaryQ, genreLabel = category.label, fallbackArtKey = category.fallbackArtKey, limit = 30, page = saavnPage) }
                    val a1 = async { fetchAudiusSearch(query = primaryQ, genreLabel = category.label, fallbackArtKey = category.fallbackArtKey, limit = 28) }
                    val a2 = async { fetchAudiusSearch(query = secondaryQ, genreLabel = category.label, fallbackArtKey = category.fallbackArtKey, limit = 24) }
                    rawBatch.addAll(interleaveLists(listOf(s1.await(), a1.await(), a2.await())))
                }
            }
        }
            featuredDeewana = featuredDeewanaDef?.await()
        }

        featuredDeewana?.let { featured ->
            rawBatch.add(0, featured)
        }

        // Strict canonical deduplication, non-Bhakti filtering, and zero 30s previews
        val cleanBatch = TrackCategoryMatcher.filterNonBhakti(rawBatch)
            .filter { isFullLengthPlayableTrack(it) }
        val strictlyUniqueNew = TrackDeduplicator.deduplicate(
            tracks = cleanBatch,
            excludeIds = excludeIds,
            excludeTitleKeys = excludeTitleKeys
        )

        val finalTracks = when {
            strictExclude -> strictlyUniqueNew.take(limit)
            strictlyUniqueNew.isNotEmpty() -> {
                if (refreshSeed > 0) {
                    val pinned = featuredDeewana?.let { feat ->
                        strictlyUniqueNew.firstOrNull { it.id == feat.id }
                    }
                    if (pinned != null) {
                        listOf(pinned) + strictlyUniqueNew
                            .filterNot { it.id == pinned.id }
                            .shuffled()
                            .take((limit - 1).coerceAtLeast(0))
                    } else {
                        strictlyUniqueNew.shuffled().take(limit)
                    }
                } else {
                    strictlyUniqueNew.take(limit)
                }
            }
            else -> {
                // Only if every single track in a manual refresh overlapped, still return deduplicated fresh order
                TrackDeduplicator.deduplicate(cleanBatch).shuffled().take(limit)
            }
        }

        if (finalTracks.isEmpty() && !strictExclude) {
            Result.failure(IllegalStateException("Could not load full-length tracks right now."))
        } else {
            Result.success(finalTracks)
        }
    }

    private fun interleaveLists(lists: List<List<TrackEntity>>): List<TrackEntity> {
        val maxLen = lists.maxOfOrNull { it.size } ?: return emptyList()
        val out = ArrayList<TrackEntity>(lists.sumOf { it.size })
        for (i in 0 until maxLen) {
            for (list in lists) {
                if (i < list.size) out.add(list[i])
            }
        }
        return out
    }

    private fun interleaveMetaLists(
        lists: List<List<SaavnCatalogApi.SaavnTrackWithMeta>>
    ): List<SaavnCatalogApi.SaavnTrackWithMeta> {
        val maxLen = lists.maxOfOrNull { it.size } ?: return emptyList()
        val out = ArrayList<SaavnCatalogApi.SaavnTrackWithMeta>(lists.sumOf { it.size })
        for (i in 0 until maxLen) {
            for (list in lists) {
                if (i < list.size) out.add(list[i])
            }
        }
        return out
    }

    /**
     * Prioritizes genuine current-month & current-year releases while preserving the interleaved
     * multi-language order within each recency tier.
     */
    private fun rankMonthMetaTracks(
        items: List<SaavnCatalogApi.SaavnTrackWithMeta>
    ): List<TrackEntity> {
        val currentYear = CurrentMonthCatalogInfo.year
        val currentMonthPrefix = CurrentMonthCatalogInfo.yearMonthPrefix
        return items
            .mapIndexed { idx, item ->
                val tier = when {
                    item.releaseDate.startsWith(currentMonthPrefix) -> 0
                    item.year >= currentYear -> 1
                    item.year == currentYear - 1 -> 2
                    else -> 3
                }
                Triple(tier, idx, item.track)
            }
            .sortedWith(compareBy<Triple<Int, Int, TrackEntity>> { it.first }.thenBy { it.second })
            .map { it.third }
    }

    private fun freshQueriesForCategory(
        category: MusicCategory,
        seed: Int,
        era: SongEra = SongEra.ALL
    ): Pair<String, String> {
        val pool = queryPoolForCategory(category, era)
        return pool[Math.abs(seed) % pool.size]
    }

    private fun queryPoolForCategory(
        category: MusicCategory,
        era: SongEra = SongEra.ALL
    ): List<Pair<String, String>> {
        val monthFull = CurrentMonthCatalogInfo.monthQueryFull
        val monthShort = CurrentMonthCatalogInfo.monthQueryShort
        val year = CurrentMonthCatalogInfo.year

        return when (category) {
            MusicCategory.ALL_SONGS -> when (era) {
                SongEra.NEW -> listOf(
                    "new hindi song $monthFull $year" to "new punjabi hit song $monthFull $year",
                    "new bhojpuri song $monthFull $year" to "new haryanvi song $monthFull $year",
                    "new bollywood song $monthFull $year" to "new south indian hit song $monthFull $year",
                    "new romantic love song $monthShort $year" to "new party dj dance song $monthShort $year",
                    "english pop global hits $monthFull $year" to "desi hip hop rap $monthFull $year",
                    "arijit singh diljit karan aujla $year" to "pawan singh masoom sharma $year",
                    "new sad heartbreak song $year" to "superhit movie bgm theme $year"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s bollywood hindi hits" to "2000s punjabi pop bhangra hits",
                    "kk mohit chauhan atif aslam 2000s" to "2000s bhojpuri classic hits",
                    "2000s south tamil telugu hits" to "2000s english pop classics",
                    "pritam a r rahman 2000s hits" to "2010s bollywood romantic party hits",
                    "2000s bollywood romantic hits" to "honey singh badshah 2010s hits"
                )
                SongEra.OLD -> listOf(
                    "1950s 1960s 70s old hindi classic" to "kishore kumar lata mangeshkar rafi",
                    "90s bollywood romantic hits" to "kumar sanu udit narayan alka yagnik",
                    "old punjabi folk classic gurdas maan" to "old bhojpuri classic manoj tiwari",
                    "jagjit singh pankaj udhas ghazal" to "old tamil telugu ilaiyaraaja spb",
                    "80s 90s retro bollywood evergreen" to "80s 90s retro global pop classic"
                )
                SongEra.ALL -> listOf(
                    "new hindi bollywood song $monthFull $year" to "punjabi hit song diljit karan aujla $year",
                    "bhojpuri superhit song pawan khesari $year" to "haryanvi hit song masoom sharma $year",
                    "south indian superhit tamil telugu $year" to "old hindi 70s 80s 90s kishore kumar sanu",
                    "bollywood romantic love hits" to "party dj dance bollywood punjabi hits",
                    "arijit singh shreya ghoshal best songs" to "2000s kk atif aslam bollywood hits",
                    "superhit movie mass bgm kgf leo" to "english global pop hits weeknd ed sheeran",
                    "jagjit singh ghazal evergreen" to "hindi sad heartbreak emotional hits",
                    "hindi lofi slowed reverb chill" to "desi hip hop rap divine raftaar badshah"
                )
            }

            MusicCategory.HINDI -> when (era) {
                SongEra.NEW -> listOf(
                    "new hindi song $monthFull $year" to "latest bollywood song $monthFull $year",
                    "arijit singh vishal mishra $monthShort $year" to "jubin nautiyal new hindi $year",
                    "hindi trending song $monthFull $year" to "new hindi romantic song $monthShort $year",
                    "shreya ghoshal darshan raval $year" to "sachin jigar pritam latest hindi $year",
                    "bollywood blockbuster hits 2025 $year" to "armaan malik sachet parampara new",
                    "new hindi party dance $year" to "tanishk bagchi badshah hindi $year",
                    "hindi heartbreak sad song $year" to "b praak atif aslam latest hindi"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s bollywood hindi hits" to "kk mohit chauhan 2000s hindi",
                    "2010s bollywood superhit hindi" to "atif aslam sonu nigam 2000s",
                    "pritam emraan hashmi 2000s hits" to "shaan sunidhi chauhan 2000s hindi",
                    "a r rahman 2000s bollywood hits" to "himesh reshammiya shankar ehsaan loy",
                    "2012 2015 2018 bollywood hits" to "arijit singh aashiqui 2 yeh jawaani"
                )
                SongEra.OLD -> listOf(
                    "1950s 1960s old hindi golden classic" to "mohammed rafi lata mangeshkar 60s",
                    "1970s kishore kumar r d burman hits" to "mukesh manna dey hemant kumar classic",
                    "1980s old bollywood evergreen hits" to "asha bhosle talat mahmood classic",
                    "90s hindi romantic song" to "kumar sanu alka yagnik udit narayan",
                    "evergreen old bollywood hits" to "abhijeet kavita krishnamurthy 90s",
                    "shah rukh khan 90s hindi hits" to "jagjit singh sadhana sargam classic"
                )
                SongEra.ALL -> listOf(
                    "new hindi bollywood hit $monthFull $year" to "old hindi 60s 70s 90s kishore kumar",
                    "arijit singh hindi hit $year" to "kumar sanu udit narayan 90s hindi",
                    "2000s kk mohit chauhan bollywood" to "lata mangeshkar mohammed rafi 60s classic",
                    "latest hindi song $monthShort $year" to "mukesh asha bhosle golden era",
                    "shreya ghoshal sonu nigam hindi" to "vishal mishra jubin nautiyal hits",
                    "pritam a r rahman evergreen hits" to "atif aslam 2010s hindi romantic",
                    "hindi travel roadtrip songs" to "jagjit singh ghazal evergreen"
                )
            }

            MusicCategory.OLD_HINDI -> listOf(
                "1950s 1960s golden era hindi songs" to "lata mangeshkar mohammed rafi 60s",
                "1970s kishore kumar r d burman hits" to "mukesh evergreen old hindi songs",
                "1980s old bollywood classic hits" to "asha bhosle laxmi pyarelal hits",
                "90s hindi bollywood romantic" to "kumar sanu udit narayan alka yagnik",
                "hemant kumar manna dey talat mahmood" to "geeta dutt shamshad begum 50s classic",
                "old hindi retro gold evergreen" to "jagjit singh sonu nigam 90s classic",
                "ddlj kuch kuch hota hai 90s hits" to "sadhana sargam kavita krishnamurthy",
                "rafi lata duet evergreen hindi" to "anuradha paudwal abhijeet 90s hits"
            )

            MusicCategory.BHOJPURI -> when (era) {
                SongEra.NEW -> listOf(
                    "new bhojpuri song $monthFull $year" to "pawan singh khesari lal $monthFull $year",
                    "latest bhojpuri hit song $monthShort $year" to "neelkamal singh shilpi raj $year",
                    "new bhojpuri dj party $monthFull $year" to "ritesh pandey new bhojpuri $year",
                    "arvind akela kallu bhojpuri $year" to "pramod premi gunjan singh bhojpuri",
                    "samar singh ankush raja $year" to "bhojpuri romantic trending $year"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s bhojpuri superhit movie songs" to "pawan singh 2010s classic bhojpuri",
                    "khesari lal 2015 superhit bhojpuri" to "nirahua amrapali bhojpuri hits",
                    "kalpana patowary 2000s bhojpuri" to "indoo sonali bhojpuri movie hits"
                )
                SongEra.OLD -> listOf(
                    "old bhojpuri classic folk song" to "manoj tiwari old bhojpuri hit",
                    "sharda sinha evergreen bhojpuri" to "bharat sharma vyas old bhojpuri",
                    "mohammed rafi old bhojpuri classic" to "lata mangeshkar old bhojpuri",
                    "classic bhojpuri birha vivah geet" to "ravi kishan old bhojpuri classic"
                )
                SongEra.ALL -> listOf(
                    "pawan singh khesari lal bhojpuri $monthShort $year" to "manoj tiwari old bhojpuri hit",
                    "new bhojpuri hit song $monthFull $year" to "sharda sinha classic bhojpuri",
                    "neelkamal singh shilpi raj bhojpuri" to "bhojpuri superhit dj song",
                    "bhojpuri romantic song" to "nirahua ritesh pandey bhojpuri",
                    "arvind akela kallu samar singh" to "kalpana patowary bharat sharma"
                )
            }

            MusicCategory.PUNJABI -> when (era) {
                SongEra.NEW -> listOf(
                    "new punjabi song $monthFull $year" to "diljit dosanjh karan aujla $monthFull $year",
                    "latest punjabi trending $monthShort $year" to "sidhu moose wala shubh punjabi",
                    "ap dhillon arjan dhillon $monthShort $year" to "cheema y prem dhillon punjabi $year",
                    "navaan sandhu tegi pannu $year" to "guru randhawa harrdy sandhu $year",
                    "jordan sandhu mankirt aulakh $year" to "ammy virk jassie gill new punjabi"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s punjabi bhangra superhits" to "babbu maan 2000s punjabi hits",
                    "amrinder gill 2010s punjabi romantic" to "bohemia yo yo honey singh 2000s",
                    "gippy grewal sharry maan 2010s" to "jazzy b sukhshinder shinda 2000s"
                )
                SongEra.OLD -> listOf(
                    "old punjabi classic folk song" to "gurdas maan classic punjabi",
                    "amar singh chamkila old punjabi" to "kuldeep manak surjit bindrakhia",
                    "hans raj hans sardool sikander" to "malkit singh daler mehndi 90s",
                    "80s 90s old punjabi evergreen" to "harbhajan maan yamla jatt folk"
                )
                SongEra.ALL -> listOf(
                    "diljit dosanjh karan aujla $monthShort $year" to "gurdas maan babbu maan punjabi",
                    "sidhu moose wala shubh punjabi" to "old punjabi classic bhangra",
                    "new punjabi song $monthFull $year" to "amrinder gill ap dhillon punjabi",
                    "punjabi bass party hits $year" to "jazzy b chamkila classic punjabi",
                    "arjan dhillon cheema y punjabi" to "surjit bindrakhia kuldeep manak"
                )
            }

            MusicCategory.HARYANVI -> when (era) {
                SongEra.NEW -> listOf(
                    "new haryanvi song $monthFull $year" to "masoom sharma dhanda nyoliwala $monthFull $year",
                    "latest haryanvi trending $monthShort $year" to "khasa aala chahar renuka panwar $year",
                    "gulzaar chhaniwala sumit goswami $year" to "kp kundu bintu pabra $year",
                    "amit saini rohtakiya aman jaji $year" to "sapna choudhary pranjal dahiya $year",
                    "haryanvi car bass attitude $year" to "uk haryanvi raj mawar $year"
                )
                SongEra.RETRO_2000S -> listOf(
                    "raju punjabi superhit haryanvi" to "sapna choudhary 2016 2018 hits",
                    "ajay hooda superhit haryanvi dj" to "md desi rockstar kd desi rock",
                    "vijay varma raju punjabi hits" to "gulzaar chhaniwala 2019 hits"
                )
                SongEra.OLD -> listOf(
                    "old haryanvi ragni folk classic" to "lakhmi chand haryanvi classic",
                    "gajender phogat old haryanvi" to "rajender kharkiya old haryanvi",
                    "evergreen haryanvi lok geet" to "old haryanvi classic folk hits"
                )
                SongEra.ALL -> listOf(
                    "masoom sharma haryanvi $monthShort $year" to "sapna choudhary raju punjabi haryanvi",
                    "new haryanvi song $monthFull $year" to "renuka panwar khasa aala chahar",
                    "dhanda nyoliwala haryanvi" to "old haryanvi folk ragni hits",
                    "gulzaar chhaniwala sumit goswami" to "ajay hooda gajender phogat haryanvi",
                    "amit saini rohtakiya kp kundu" to "raj mawar pranjal dahiya haryanvi"
                )
            }

            MusicCategory.BOLLYWOOD -> when (era) {
                SongEra.NEW -> listOf(
                    "new bollywood song $monthFull $year" to "latest bollywood movie songs $monthFull $year",
                    "bollywood trending $monthShort $year" to "arijit singh pritam bollywood $year",
                    "bollywood romantic 2025 $year" to "vishal shekhar sachin jigar $year",
                    "bollywood dance party $year" to "shankar ehsaan loy anirudh bollywood"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s bollywood iconic movie hits" to "2010s bollywood superhit songs",
                    "srk salman hrithik 2000s bollywood" to "sonu nigam shaan kk bollywood"
                )
                SongEra.OLD -> listOf(
                    "50s 60s 70s bollywood golden hits" to "lata mangeshkar rafi kishore",
                    "80s 90s bollywood evergreen hits" to "kumar sanu alka yagnik bollywood"
                )
                SongEra.ALL -> listOf(
                    "new bollywood song $monthFull $year" to "bollywood 90s classic hits",
                    "bollywood 2000s nostalgic hits" to "bollywood 70s golden era",
                    "bollywood party dance hits" to "bollywood romantic evergreen",
                    "pritam arijit bollywood" to "a r rahman bollywood hits"
                )
            }

            MusicCategory.SOUTH_SONGS -> when (era) {
                SongEra.NEW -> listOf(
                    "new tamil telugu song $monthFull $year" to "anirudh ravichander $monthFull $year",
                    "new malayalam kannada song $monthShort $year" to "devi sri prasad thaman $year",
                    "pushpa 2 devara kalki leo south" to "gv prakash sam cs tamil $year",
                    "sid sriram latest south $year" to "sushin shyam hesham abdul wahab"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s tamil telugu superhit songs" to "harris jayaraj yuvan shankar 2000s",
                    "devi sri prasad 2000s telugu" to "a r rahman 2000s tamil classics"
                )
                SongEra.OLD -> listOf(
                    "old tamil telugu 70s 80s 90s classic" to "ilayaraja sp balasubrahmanyam",
                    "k s chithra yesudas south classic" to "s janaki p susheela evergreen",
                    "90s south melody classic" to "a r rahman vidyasagar deva tamil"
                )
                SongEra.ALL -> listOf(
                    "anirudh tamil hit song $monthShort $year" to "ilayaraja spb classic south",
                    "sid sriram tamil telugu" to "pushpa 2 rrr leo south song",
                    "tamil romantic hit song" to "malayalam kannada hit song $year",
                    "devi sri prasad telugu hits" to "thaman yuvan shankar raja"
                )
            }

            MusicCategory.ROMANTIC -> when (era) {
                SongEra.NEW -> listOf(
                    "new hindi romantic song $monthFull $year" to "arijit shreya love song $monthFull $year",
                    "latest love song $monthShort $year" to "jubin nautiyal vishal mishra love",
                    "shreya ghoshal darshan raval love" to "punjabi romantic love song $year"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s bollywood romantic hits" to "atif aslam kk love songs",
                    "mohit chauhan sonu nigam romantic" to "2010s hindi love melody"
                )
                SongEra.OLD -> listOf(
                    "old hindi romantic 60s 70s classic" to "kishore kumar lata romantic",
                    "90s romantic kumar sanu alka" to "mohammed rafi timeless love songs"
                )
                SongEra.ALL -> listOf(
                    "hindi romantic love song $monthShort $year" to "90s romantic kumar sanu udit",
                    "arijit singh atif aslam romantic" to "kishore kumar lata romantic gold",
                    "punjabi south romantic melody" to "shreya ghoshal kk love songs"
                )
            }

            MusicCategory.SAD_HEARTBREAK -> when (era) {
                SongEra.NEW -> listOf(
                    "new hindi sad song $monthFull $year" to "arijit singh b praak sad $year",
                    "latest heartbreak song $monthShort $year" to "vishal mishra jubin sad $year"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s bollywood sad heartbreak" to "kk atif aslam emotional songs",
                    "emraan hashmi sad hits 2000s" to "himesh sonu nigam sad songs"
                )
                SongEra.OLD -> listOf(
                    "old hindi sad classic mukesh" to "jagjit singh sad ghazal classic",
                    "kishore kumar rafi sad evergreen" to "90s kumar sanu alka sad songs"
                )
                SongEra.ALL -> listOf(
                    "hindi sad heartbreak song $monthShort $year" to "mukesh kishore sad classic",
                    "arijit singh b praak sad hits" to "jagjit singh emotional ghazals",
                    "kk atif aslam heartbreak hits" to "punjabi sad soulful songs"
                )
            }

            MusicCategory.PARTY_DJ -> when (era) {
                SongEra.NEW -> listOf(
                    "new party dj song $monthFull $year" to "new club dance remix $monthFull $year",
                    "badshah honey singh diljit $monthShort $year" to "wedding dj dance song $year",
                    "bhojpuri haryanvi dj party $year" to "electronic club remix $year"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s bollywood club party hits" to "honey singh 2010s party anthems",
                    "dj sukhi bollywood remix 2000s" to "punjabi bhangra dj 2000s"
                )
                SongEra.OLD -> listOf(
                    "80s 90s bollywood disco dance" to "bappi lahiri disco classic",
                    "old bollywood wedding dance classic" to "90s govinda dance party hits"
                )
                SongEra.ALL -> listOf(
                    "party dj dance hits $monthShort $year" to "honey singh badshah club anthems",
                    "bollywood wedding dj remix" to "punjabi bhangra bass party",
                    "80s 90s disco dance classic" to "haryanvi bhojpuri dj hits"
                )
            }

            MusicCategory.GHAZAL_RETRO -> listOf(
                "jagjit singh evergreen ghazals" to "pankaj udhas best ghazals",
                "mehdi hassan ghulam ali ghazal" to "talat aziz chitra singh ghazal",
                "begum akhtar farida khanum classic" to "hariharan bhupinder singh ghazal",
                "old retro 50s 60s 70s classic" to "noor jehan lata mangeshkar ghazal"
            )

            MusicCategory.ENGLISH_GLOBAL -> when (era) {
                SongEra.NEW -> listOf(
                    "new english pop song $monthFull $year" to "top global billboard hits $monthFull $year",
                    "trending english song $monthShort $year" to "the weeknd sabrina carpenter billie eilish $year",
                    "bruno mars dua lipa ed sheeran $year" to "kpop bts blackpink global $year"
                )
                SongEra.RETRO_2000S -> listOf(
                    "2000s english pop rock hits" to "coldplay linkin park eminem 2000s",
                    "rihanna justin bieber avicii 2010s" to "alan walker maroon 5 chainsmokers"
                )
                SongEra.OLD -> listOf(
                    "70s 80s 90s english classic rock pop" to "michael jackson queen beatles",
                    "80s 90s retro english hits" to "backstreet boys celine dion classic"
                )
                SongEra.ALL -> listOf(
                    "english pop hits $monthShort $year" to "michael jackson queen 80s classic",
                    "the weeknd ed sheeran coldplay" to "alan walker electronic edm hits",
                    "taylor swift billie eilish dua lipa" to "2000s english rock rnb hits"
                )
            }

            MusicCategory.REGIONAL_MIX -> when (era) {
                SongEra.NEW -> listOf(
                    "new marathi gujarati song $monthFull $year" to "new rajasthani bengali song $monthFull $year",
                    "new pahadi odia assamese song $year" to "regional trending hits $monthShort $year",
                    "new marathi song $year ajay atul" to "new gujarati garba song $year"
                )
                SongEra.RETRO_2000S -> listOf(
                    "marathi superhit 2010s sairat" to "gujarati falguni pathak hits",
                    "bengali 2000s anupam roy hits" to "rajasthani mame khan folk hits"
                )
                SongEra.OLD -> listOf(
                    "old marathi classic bhavgeet" to "old bengali rabindra sangeet kishore",
                    "old gujarati folk lokgeet" to "old rajasthani classic folk song"
                )
                SongEra.ALL -> listOf(
                    "marathi hit song ajay atul" to "gujarati hit song aditya gadhvi",
                    "rajasthani folk dj song" to "bengali hit song arijit shreya",
                    "pahadi garhwali kumaoni hits" to "odia assamese kashmiri hit song"
                )
            }

            MusicCategory.WORKOUT_GYM -> listOf(
                "gym workout motivation song $monthFull $year" to "punjabi gym bass sidhu shubh",
                "bollywood workout motivation anthem" to "phonk gym hardstyle bass $year",
                "eminem divine krsna workout rap" to "haryanvi gym bass masoom sharma",
                "epic workout pump energy hits" to "south mass gym beast mode bgm"
            )

            MusicCategory.SUPERHIT_BGM -> listOf(
                "kgf bgm theme" to "vikram leo anirudh bgm",
                "salaar bgm mass" to "jailer hukum bgm theme",
                "pushpa 2 bgm theme 2026" to "baahubali rrr bgm",
                "mass south bgm theme 2026" to "epic cinematic indian bgm",
                "animal bgm theme" to "jawan pathaan mass bgm",
                "master kaithi rolex bgm" to "kalki devara epic bgm",
                "ravi basrur mass bgm" to "mm keeravani epic orchestral theme"
            )
            MusicCategory.LOFI_ALL -> listOf(
                "arijit singh lofi slowed reverb" to "bollywood lofi slowed reverb 2026",
                "atif aslam lofi slowed" to "punjabi lofi slowed reverb",
                "shreya ghoshal lofi" to "kishore kumar lofi chill",
                "sidhu moose wala lofi" to "jubin nautiyal lofi slowed",
                "hindi romantic lofi slowed" to "haryanvi bhojpuri lofi chill",
                "kk mohit chauhan lofi slowed" to "old hindi 90s lofi remix",
                "tamil telugu lofi slowed reverb" to "ap dhillon diljit lofi chill"
            )
            MusicCategory.PHONK -> listOf(
                "phonk drift bass 2026" to "brazilian phonk 2026",
                "aggressive phonk" to "cowbell phonk",
                "phonk house" to "car bass phonk",
                "dark phonk" to "sigma phonk",
                "gym workout phonk" to "funk montagem phonk",
                "drift racing phonk" to "underground memphis phonk"
            )
            MusicCategory.HIP_HOP -> listOf(
                "desi hip hop rap $monthFull $year" to "hip hop rap hits $monthShort $year",
                "indian hip hop" to "krishna divine emiway rap",
                "raftaar badshah ikka hip hop" to "seedhe maut mc stan rap",
                "underground hip hop" to "trap rap beats 2026",
                "boom bap old school 90s rap" to "eminem drake kendrick hip hop",
                "karan aujla bohemia rap" to "hanumankind desi rap 2026"
            )
            MusicCategory.LATEST_HITS -> listOf(
                "new hindi song $monthFull $year" to "new bollywood song $monthFull $year",
                "new punjabi song $monthFull $year" to "new bhojpuri song $monthFull $year",
                "new haryanvi song $monthFull $year" to "new south indian song $monthFull $year",
                "latest trending song $monthShort $year" to "new romantic love song $monthFull $year",
                "new party dj dance song $monthFull $year" to "top global english hits $monthFull $year",
                "arijit singh vishal mishra $monthShort $year" to "diljit karan aujla $monthShort $year",
                "pawan singh khesari lal $monthShort $year" to "masoom sharma anirudh $year",
                "new desi hip hop rap $monthFull $year" to "viral trending songs india $year"
            )
            MusicCategory.CHILL -> listOf(
                "lofi hindi chill 2026" to "chill beats",
                "midnight lofi" to "ambient chill",
                "study lofi beats" to "relaxing instrumental",
                "rainy night acoustic hindi" to "soft indie chill songs",
                "coffee shop chill lofi" to "deep focus ambient beats"
            )
            MusicCategory.FULL_MIXES -> listOf("" to "")
        }
    }

    suspend fun fetchCategoryAlbums(
        category: MusicCategory,
        seedTracks: List<TrackEntity> = emptyList(),
        limit: Int = 10,
        refreshSeed: Int = 0,
        era: SongEra = SongEra.ALL
    ): Result<List<MusicAlbum>> = withContext(Dispatchers.IO) {
        val collected = LinkedHashMap<String, MusicAlbum>()
        val effectiveEra = if (category == MusicCategory.OLD_HINDI) SongEra.OLD else era
        val queries = freshQueriesForCategory(category, refreshSeed, effectiveEra)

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
                coroutineScope {
                    val s1 = async { SaavnCatalogApi.searchAlbums(queries.first, category.label, category.fallbackArtKey, limit) }
                    val s2 = async { SaavnCatalogApi.searchAlbums(queries.second, category.label, category.fallbackArtKey, 6) }
                    val a1 = async { fetchAudiusTrendingAlbums(category.label, category.fallbackArtKey, limit) }
                    val sp = async { spotifyApi?.searchAlbums(queries.first, limit = 5).orEmpty() }
                    s1.await().forEach { collected.putIfAbsent(it.id, it) }
                    s2.await().forEach { collected.putIfAbsent(it.id, it) }
                    a1.await().forEach { collected.putIfAbsent(it.id, it) }
                    sp.await().forEach { collected.putIfAbsent(it.id, it) }
                }
            }

            else -> {
                coroutineScope {
                    val saavnDef = async { SaavnCatalogApi.searchAlbums(queries.first, category.label, category.fallbackArtKey, limit) }
                    val audiusDef = async { fetchAudiusSearchAlbums(queries.first, category.label, category.fallbackArtKey, limit) }
                    val spotifyDef = async { spotifyApi?.searchAlbums(queries.first, limit = 5).orEmpty() }

                    saavnDef.await().forEach { collected.putIfAbsent(it.id, it) }
                    audiusDef.await().forEach { collected.putIfAbsent(it.id, it) }
                    spotifyDef.await().forEach { collected.putIfAbsent(it.id, it) }
                }
                if (collected.size < 4) {
                    SaavnCatalogApi.searchAlbums(queries.second, category.label, category.fallbackArtKey, 6)
                        .forEach { collected.putIfAbsent(it.id, it) }
                }
                if (collected.size < 4) {
                    fetchAudiusSearchAlbums(queries.second, category.label, category.fallbackArtKey, limit)
                        .forEach { collected.putIfAbsent(it.id, it) }
                }
                if (collected.size < 3 && (category == MusicCategory.HINDI || category == MusicCategory.OLD_HINDI || category == MusicCategory.BOLLYWOOD || category == MusicCategory.BHOJPURI || category == MusicCategory.PUNJABI || category == MusicCategory.HARYANVI)) {
                    fetchInternetArchiveAlbums(queries.second, category.label, category.fallbackArtKey, 4)
                        .forEach { collected.putIfAbsent(it.id, it) }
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
            val saavnDef = async { SaavnCatalogApi.searchAlbums(trimmed, "Album", fallbackArtKey, limit) }
            val audiusDef = async { fetchAudiusSearchAlbums(trimmed, "Album", fallbackArtKey, limit) }
            val spotifyDef = async { spotifyApi?.searchAlbums(trimmed, limit = 6).orEmpty() }

            saavnDef.await().forEach { collected.putIfAbsent(it.id, it) }
            spotifyDef.await().forEach { collected.putIfAbsent(it.id, it) }
            audiusDef.await().forEach { collected.putIfAbsent(it.id, it) }
        }

        if (collected.size < 3) {
            fetchInternetArchiveAlbums(trimmed, "Album", fallbackArtKey, 3)
                .forEach { collected.putIfAbsent(it.id, it) }
        }

        Result.success(collected.values.toList().take(limit))
    }

    suspend fun fetchAlbumTracks(album: MusicAlbum): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        if (album.tracks.isNotEmpty()) {
            return@withContext Result.success(
                TrackDeduplicator.deduplicate(album.tracks.filter { isFullLengthPlayableTrack(it) })
            )
        }
        when {
            album.id.startsWith("saavn_album_") -> {
                val rawId = album.id.removePrefix("saavn_album_")
                val tracks = TrackDeduplicator.deduplicate(
                    SaavnCatalogApi.fetchAlbumTracks(
                        saavnAlbumId = rawId,
                        albumTitle = album.title,
                        fallbackArtKey = album.localArtworkKey
                    ).filter { isFullLengthPlayableTrack(it) }
                )
                return@withContext if (tracks.isNotEmpty()) Result.success(tracks)
                else Result.failure(IllegalStateException("Album tracks unavailable right now."))
            }

            album.id.startsWith("audius_album_") -> {
                val rawId = album.id.removePrefix("audius_album_")
                val endpoint = "$AUDIUS_BASE/playlists/$rawId/tracks?app_name=$APP_NAME"
                val tracks = TrackDeduplicator.deduplicate(
                    fetchAudiusEndpoint(
                        endpoint = endpoint,
                        genreLabel = album.genre,
                        fallbackArtKey = album.localArtworkKey,
                        forcedAlbumTitle = album.title
                    ).filter { isFullLengthPlayableTrack(it) }
                )
                return@withContext if (tracks.isNotEmpty()) Result.success(tracks)
                else Result.failure(IllegalStateException("Album tracks unavailable right now."))
            }

            album.id.startsWith("spotify_album_") -> {
                val rawId = album.id.removePrefix("spotify_album_")
                val tracks = TrackDeduplicator.deduplicate(
                    spotifyApi?.fetchAlbumTracks(rawId, album.title, album.artworkUrl).orEmpty()
                        .filter { isFullLengthPlayableTrack(it) }
                )
                return@withContext if (tracks.isNotEmpty()) Result.success(tracks)
                else Result.failure(IllegalStateException("Connect Spotify to load Spotify album tracks."))
            }

            album.id.startsWith("spotify_playlist_") -> {
                val rawId = album.id.removePrefix("spotify_playlist_")
                val tracks = TrackDeduplicator.deduplicate(
                    spotifyApi?.fetchPlaylistTracks(rawId, album.title).orEmpty()
                        .filter { isFullLengthPlayableTrack(it) }
                )
                return@withContext if (tracks.isNotEmpty()) Result.success(tracks)
                else Result.failure(IllegalStateException("Connect Spotify to load Spotify playlist tracks."))
            }
        }
        Result.success(TrackDeduplicator.deduplicate(album.tracks.filter { isFullLengthPlayableTrack(it) }))
    }

    suspend fun searchTracks(
        query: String,
        genreTag: String? = null,
        fallbackArtKey: String = "aurora",
        limit: Int = 55
    ): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext Result.success(emptyList())

        val rawBatch = ArrayList<TrackEntity>(limit * 2)
        val isDeewanaLookup = isNetflixDeewanaQuery(trimmed)

        coroutineScope {
            val netflixDeewanaDef = if (isDeewanaLookup) {
                async { fetchNetflixDeewanaTrack() }
            } else null
            val saavnPage1 = async {
                SaavnCatalogApi.searchSongs(
                    query = trimmed,
                    genreLabel = genreTag ?: "Full Song",
                    fallbackArtKey = fallbackArtKey,
                    limit = 35,
                    page = 1
                )
            }
            val saavnPage2 = async {
                SaavnCatalogApi.searchSongs(
                    query = trimmed,
                    genreLabel = genreTag ?: "Full Song",
                    fallbackArtKey = fallbackArtKey,
                    limit = 25,
                    page = 2
                )
            }
            val audiusDef = async {
                fetchAudiusSearch(
                    query = trimmed,
                    genreLabel = genreTag,
                    fallbackArtKey = fallbackArtKey,
                    limit = 22
                )
            }
            val spotifyDef = async {
                spotifyApi?.searchTracks(trimmed, limit = 16).orEmpty()
            }

            netflixDeewanaDef?.await()?.let { rawBatch.add(it) }
            // Full-length Spotify alternative (Saavn page 1 + page 2) + Audius first, then Spotify
            rawBatch.addAll(saavnPage1.await())
            rawBatch.addAll(saavnPage2.await())
            rawBatch.addAll(audiusDef.await())
            rawBatch.addAll(spotifyDef.await())
        }

        var unique = TrackDeduplicator.deduplicate(
            TrackCategoryMatcher.filterNonBhakti(rawBatch).filter { isFullLengthPlayableTrack(it) }
        )

        if (unique.size < 10) {
            rawBatch.addAll(
                fetchInternetArchiveFullSongs(
                    query = trimmed,
                    genreLabel = genreTag ?: "Full Song",
                    fallbackArtKey = fallbackArtKey,
                    limit = 12
                )
            )
            unique = TrackDeduplicator.deduplicate(
                TrackCategoryMatcher.filterNonBhakti(rawBatch).filter { isFullLengthPlayableTrack(it) }
            )
        }

        Result.success(unique.take(limit))
    }

    /**
     * Searches ANY singer/artist worldwide across featured Indian/Global singers,
     * Saavn full catalog, Spotify Web API (when connected), and Deezer Public API (portraits).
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
            val saavnDef = async { SaavnCatalogApi.searchArtists(trimmed, limit = 10) }
            val spotifyDef = async { spotifyApi?.searchArtists(trimmed, limit = 10).orEmpty() }
            val deezerDef = async { SingersCatalog.searchDeezerArtists(trimmed, limit = 12) }

            SingersCatalog.featuredSingers
                .filter { it.name.contains(trimmed, ignoreCase = true) || it.category.contains(trimmed, ignoreCase = true) }
                .forEach { addArtist(it) }

            saavnDef.await().forEach { addArtist(it) }
            spotifyDef.await().forEach { addArtist(it) }
            deezerDef.await().forEach { addArtist(it) }
        }

        Result.success(collected.values.toList().take(limit))
    }

    /**
     * Loads a complete singer profile: portrait, ALL songs of the tapped singer ranked with
     * New & Trending (2025–2026 & top viral hits) first followed by their complete catalog,
     * and the Lo-Fi version of EVERY song of that singer in [MusicArtist.lofiTracks].
     */
    suspend fun fetchArtistProfile(artist: MusicArtist): Result<MusicArtist> = withContext(Dispatchers.IO) {
        val name = artist.name.trim()
        val genreLabel = artist.category.substringBefore("•").trim().ifBlank { "New & Trending" }
        data class RankedArtistCandidate(
            val track: TrackEntity,
            val isDirectArtistMatch: Boolean,
            val isFromNewTrendingQuery: Boolean,
            val year: Int,
            val playCount: Long,
            val orderIndex: Int
        )
        val rawLofiCandidates = ArrayList<RankedArtistCandidate>(140)
        var enrichedArtist = artist

        val candidates = ArrayList<RankedArtistCandidate>(220)

        coroutineScope {
            val saavnNew2026 = async {
                SaavnCatalogApi.searchSongsWithMeta("$name new song 2026", genreLabel, artist.localArtworkKey, limit = 40, page = 1)
            }
            val saavnTrending = async {
                SaavnCatalogApi.searchSongsWithMeta("$name trending hit song 2025 2026", genreLabel, artist.localArtworkKey, limit = 40, page = 1)
            }
            val saavnLatest = async {
                SaavnCatalogApi.searchSongsWithMeta("$name latest song", genreLabel, artist.localArtworkKey, limit = 35, page = 1)
            }
            val saavnAllP1 = async {
                SaavnCatalogApi.searchSongsWithMeta(name, genreLabel, artist.localArtworkKey, limit = 40, page = 1)
            }
            val saavnAllP2 = async {
                SaavnCatalogApi.searchSongsWithMeta(name, genreLabel, artist.localArtworkKey, limit = 40, page = 2)
            }
            val saavnAllP3 = async {
                SaavnCatalogApi.searchSongsWithMeta(name, genreLabel, artist.localArtworkKey, limit = 35, page = 3)
            }
            val saavnArtistLookup = async {
                SaavnCatalogApi.searchArtists(name, limit = 3)
            }
            // Comprehensive All Lo-Fi Songs queries for every singer & artist
            val saavnLofiP1 = async {
                SaavnCatalogApi.searchSongsWithMeta("$name lofi", "Lo-Fi", "horizon", limit = 40, page = 1)
            }
            val saavnLofiP2 = async {
                SaavnCatalogApi.searchSongsWithMeta("$name lofi", "Lo-Fi", "horizon", limit = 35, page = 2)
            }
            val saavnLofiSlowed = async {
                SaavnCatalogApi.searchSongsWithMeta("$name slowed reverb", "Lo-Fi", "horizon", limit = 35, page = 1)
            }
            val saavnLofiRemix = async {
                SaavnCatalogApi.searchSongsWithMeta("$name lofi remix", "Lo-Fi", "horizon", limit = 30, page = 1)
            }
            val audiusAllDef = async { fetchAudiusSearch("$name 2026", genreLabel, artist.localArtworkKey, 16) }
            val audiusLofiDef = async { fetchAudiusSearch("$name lofi slowed reverb", "Lo-Fi", "horizon", 24) }
            val deezerPortraitDef = async {
                SingersCatalog.searchDeezerArtists(name, limit = 3)
                    .firstOrNull { it.name.equals(name, ignoreCase = true) }
                    ?: SingersCatalog.searchDeezerArtists(name, limit = 1).firstOrNull()
            }
            val spotifyAllDef = async { spotifyApi?.fetchArtistTopTracks(name, artist.spotifyArtistId, lofiOnly = false).orEmpty() }
            val spotifyLofiDef = async { spotifyApi?.fetchArtistTopTracks(name, artist.spotifyArtistId, lofiOnly = true).orEmpty() }

            val dzPortrait = deezerPortraitDef.await()
            val saavnArtistMatch = saavnArtistLookup.await()
                .firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: saavnArtistLookup.await().firstOrNull()

            enrichedArtist = artist.copy(
                imageUrl = artist.imageUrl.ifBlank { dzPortrait?.imageUrl.orEmpty() }.ifBlank { saavnArtistMatch?.imageUrl.orEmpty() },
                followersLabel = artist.followersLabel.ifBlank { dzPortrait?.followersLabel.orEmpty() },
                deezerArtistId = artist.deezerArtistId ?: dzPortrait?.deezerArtistId
            )

            var seq = 0
            fun addMetaList(
                target: MutableList<RankedArtistCandidate>,
                list: List<SaavnCatalogApi.SaavnTrackWithMeta>,
                fromNewTrending: Boolean
            ) {
                for (item in list) {
                    if (!isFullLengthPlayableTrack(item.track)) continue
                    target.add(
                        RankedArtistCandidate(
                            track = item.track,
                            isDirectArtistMatch = artistMatchesTrack(item.track.artist, name) ||
                                item.track.title.contains(name, ignoreCase = true),
                            isFromNewTrendingQuery = fromNewTrending,
                            year = item.year,
                            playCount = item.playCount,
                            orderIndex = seq++
                        )
                    )
                }
            }

            fun addPlainList(
                target: MutableList<RankedArtistCandidate>,
                list: List<TrackEntity>,
                fromNewTrending: Boolean
            ) {
                for (t in list) {
                    if (!isFullLengthPlayableTrack(t)) continue
                    target.add(
                        RankedArtistCandidate(
                            track = t,
                            isDirectArtistMatch = artistMatchesTrack(t.artist, name) ||
                                t.title.contains(name, ignoreCase = true),
                            isFromNewTrendingQuery = fromNewTrending,
                            year = 0,
                            playCount = 0L,
                            orderIndex = seq++
                        )
                    )
                }
            }

            // New & Trending queries first, then complete multi-page full-length catalog
            addMetaList(candidates, saavnNew2026.await(), fromNewTrending = true)
            addMetaList(candidates, saavnTrending.await(), fromNewTrending = true)
            addMetaList(candidates, saavnLatest.await(), fromNewTrending = true)
            addMetaList(candidates, saavnAllP1.await(), fromNewTrending = false)
            addMetaList(candidates, saavnAllP2.await(), fromNewTrending = false)
            addMetaList(candidates, saavnAllP3.await(), fromNewTrending = false)
            addPlainList(candidates, spotifyAllDef.await(), fromNewTrending = false)
            addPlainList(candidates, audiusAllDef.await(), fromNewTrending = false)

            // Collect ALL Lo-Fi / Slowed+Reverb songs for this artist
            addMetaList(rawLofiCandidates, saavnLofiP1.await(), fromNewTrending = true)
            addMetaList(rawLofiCandidates, saavnLofiSlowed.await(), fromNewTrending = true)
            addMetaList(rawLofiCandidates, saavnLofiRemix.await(), fromNewTrending = false)
            addMetaList(rawLofiCandidates, saavnLofiP2.await(), fromNewTrending = false)
            addPlainList(rawLofiCandidates, audiusLofiDef.await(), fromNewTrending = false)
            addPlainList(rawLofiCandidates, spotifyLofiDef.await(), fromNewTrending = false)
        }

        val matchedCandidates = candidates.filter { it.isDirectArtistMatch }
        val fallbackCandidates = candidates.filterNot { it.isDirectArtistMatch }

        // Sort strictly so the tapped singer's New & Trending (2025–2026 & viral hits) appear at the very top,
        // followed by their recent trending hits and full complete catalog.
        val rankedMatched = matchedCandidates.sortedWith(
            compareByDescending<RankedArtistCandidate> { it.year >= 2025 }
                .thenByDescending { it.isFromNewTrendingQuery && (it.year >= 2024 || it.year == 0) }
                .thenByDescending { if (it.year >= 2022) it.year else 0 }
                .thenByDescending { it.playCount }
                .thenByDescending { it.year }
                .thenBy { it.orderIndex }
        ).map { it.track }

        val rankedFallback = fallbackCandidates.sortedWith(
            compareByDescending<RankedArtistCandidate> { it.isFromNewTrendingQuery }
                .thenByDescending { it.year }
                .thenByDescending { it.playCount }
                .thenBy { it.orderIndex }
        ).map { it.track }

        val orderedAll = if (rankedMatched.size >= 15) {
            rankedMatched + rankedFallback.take(10)
        } else {
            rankedMatched + rankedFallback
        }

        val uniqueAll = TrackDeduplicator.deduplicate(
            TrackCategoryMatcher.filterNonBhakti(orderedAll).filter { isFullLengthPlayableTrack(it) }
        )

        // Build genuine online Lo-Fi / Slowed+Reverb matches first
        val lofiTaggedFromAll = uniqueAll.filter { isLofiStyledTrack(it) }
        val rankedOnlineLofi = rawLofiCandidates
            .sortedWith(
                compareByDescending<RankedArtistCandidate> { it.isDirectArtistMatch }
                    .thenByDescending { isLofiStyledTrack(it.track) }
                    .thenByDescending { it.year >= 2024 }
                    .thenByDescending { it.playCount }
                    .thenBy { it.orderIndex }
            )
            .map { it.track }

        val uniqueOnlineLofi = TrackDeduplicator.deduplicate(
            TrackCategoryMatcher.filterNonBhakti(rankedOnlineLofi + lofiTaggedFromAll)
                .filter { isFullLengthPlayableTrack(it) }
        )

        // Map EVERY song of this singer/artist into a Lo-Fi version inside the Lo-Fi section:
        // prefer genuine online Lo-Fi uploads when available for a song, and automatically provide
        // a real playable Lo-Fi Slowed+Warm version for every remaining song of the singer.
        val onlineLofiByBaseKey = LinkedHashMap<String, TrackEntity>(uniqueOnlineLofi.size)
        for (lofiTrack in uniqueOnlineLofi) {
            val baseKey = lofiBaseTitleKey(lofiTrack.title)
            if (baseKey.isNotEmpty()) {
                onlineLofiByBaseKey.putIfAbsent(baseKey, lofiTrack)
            }
        }

        val usedOnlineIds = HashSet<String>()
        val combinedLofiVersions = ArrayList<TrackEntity>(uniqueAll.size + uniqueOnlineLofi.size)
        for (song in uniqueAll) {
            val baseKey = lofiBaseTitleKey(song.title)
            val matchedOnline = onlineLofiByBaseKey[baseKey]
            if (matchedOnline != null && usedOnlineIds.add(matchedOnline.id)) {
                combinedLofiVersions.add(matchedOnline)
            } else if (isLofiStyledTrack(song)) {
                if (usedOnlineIds.add(song.id)) {
                    combinedLofiVersions.add(song)
                }
            } else {
                combinedLofiVersions.add(toLofiVersionTrack(song))
            }
        }
        for (online in uniqueOnlineLofi) {
            if (usedOnlineIds.add(online.id)) {
                combinedLofiVersions.add(online)
            }
        }

        val uniqueLofi = TrackDeduplicator.deduplicate(combinedLofiVersions)

        val resolvedImage = enrichedArtist.imageUrl
            .ifBlank { uniqueAll.firstOrNull { it.artworkUrl.startsWith("https://") }?.artworkUrl.orEmpty() }

        val finalArtist = enrichedArtist.copy(
            imageUrl = resolvedImage,
            tracks = uniqueAll,
            lofiTracks = uniqueLofi,
            albums = emptyList()
        )
        Result.success(finalArtist)
    }

    /**
     * Fetches additional pages of songs for a singer so scrolling down inside any singer's profile
     * continuously loads ALL of their songs without duplicates.
     */
    suspend fun fetchMoreArtistTracks(
        artist: MusicArtist,
        page: Int,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet()
    ): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        val name = artist.name.trim()
        val genreLabel = artist.category.substringBefore("•").trim().ifBlank { "New & Trending" }
        val queryPool = listOf(
            name,
            "$name hit song",
            "$name new song 2025 2026",
            "$name romantic sad party song",
            "$name top songs"
        )
        val primaryQuery = queryPool[(page - 1).coerceAtLeast(0) % queryPool.size]
        val saavnPage = page.coerceAtLeast(1)

        val fetched = coroutineScope {
            val p1 = async {
                SaavnCatalogApi.searchSongsWithMeta(name, genreLabel, artist.localArtworkKey, limit = 40, page = saavnPage)
            }
            val p2 = async {
                SaavnCatalogApi.searchSongsWithMeta(primaryQuery, genreLabel, artist.localArtworkKey, limit = 30, page = ((saavnPage - 1) / 2) + 1)
            }
            p1.await() + p2.await()
        }

        val matchedFirst = fetched
            .sortedWith(
                compareByDescending<SaavnCatalogApi.SaavnTrackWithMeta> { artistMatchesTrack(it.track.artist, name) }
                    .thenByDescending { it.year }
                    .thenByDescending { it.playCount }
            )
            .map { it.track }

        val unique = TrackDeduplicator.deduplicate(
            tracks = TrackCategoryMatcher.filterNonBhakti(matchedFirst).filter { isFullLengthPlayableTrack(it) },
            excludeIds = excludeIds,
            excludeTitleKeys = excludeTitleKeys
        )
        Result.success(unique)
    }

    /**
     * Fetches additional pages of Lo-Fi / Slowed + Reverb songs for a singer so scrolling inside
     * any singer's Lo-Fi section continuously loads ALL of their Lo-Fi songs without duplicates.
     */
    suspend fun fetchMoreArtistLofiTracks(
        artist: MusicArtist,
        page: Int,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet()
    ): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        val name = artist.name.trim()
        val lofiQueries = listOf(
            "$name lofi",
            "$name slowed reverb",
            "$name lofi remix",
            "$name lofi chill",
            "$name slowed and reverb"
        )
        val primaryQuery = lofiQueries[(page - 1).coerceAtLeast(0) % lofiQueries.size]
        val saavnPage = page.coerceAtLeast(1)

        val fetched = coroutineScope {
            val p1 = async {
                SaavnCatalogApi.searchSongsWithMeta("$name lofi", "Lo-Fi", artist.localArtworkKey, limit = 30, page = saavnPage)
            }
            val p2 = async {
                SaavnCatalogApi.searchSongsWithMeta(primaryQuery, "Lo-Fi", artist.localArtworkKey, limit = 25, page = ((saavnPage - 1) / 2) + 1)
            }
            val pCatalog = async {
                SaavnCatalogApi.searchSongsWithMeta(name, "Lo-Fi", artist.localArtworkKey, limit = 35, page = saavnPage + 2)
            }
            p1.await() + p2.await() + pCatalog.await()
        }

        val matchedFirst = fetched
            .sortedWith(
                compareByDescending<SaavnCatalogApi.SaavnTrackWithMeta> {
                    artistMatchesTrack(it.track.artist, name) || it.track.title.contains(name, ignoreCase = true)
                }
                    .thenByDescending { isLofiStyledTrack(it.track) }
                    .thenByDescending { it.year }
                    .thenByDescending { it.playCount }
            )
            .map { meta ->
                if (isLofiStyledTrack(meta.track)) meta.track else toLofiVersionTrack(meta.track)
            }

        val unique = TrackDeduplicator.deduplicate(
            tracks = TrackCategoryMatcher.filterNonBhakti(matchedFirst).filter { isFullLengthPlayableTrack(it) },
            excludeIds = excludeIds,
            excludeTitleKeys = excludeTitleKeys
        )
        Result.success(unique)
    }

    private fun artistMatchesTrack(trackArtist: String, singerName: String): Boolean {
        val cleanTrackArtist = trackArtist.lowercase().replace(Regex("[^a-z0-9 ]"), " ")
        val cleanSinger = singerName.lowercase().replace(Regex("[^a-z0-9 ]"), " ").trim()
        if (cleanSinger.isEmpty() || cleanTrackArtist.isBlank()) return false
        if (cleanTrackArtist.contains(cleanSinger)) return true
        val tokens = cleanSinger.split(Regex("\\s+")).filter { it.length >= 3 }
        if (tokens.isEmpty()) return cleanTrackArtist.contains(cleanSinger)
        return tokens.all { cleanTrackArtist.contains(it) }
    }

    private fun isNetflixDeewanaQuery(query: String): Boolean {
        val q = query.lowercase()
        return q.contains("deewana") ||
            q.contains("diwana") ||
            q.contains("bachay") ||
            q.contains("samait") ||
            q.contains("fawad") ||
            q.contains("shae gill") ||
            q.contains("rohail") ||
            q.contains("netflix")
    }

    private fun isNetflixDeewanaTrack(track: TrackEntity): Boolean {
        val title = track.title.lowercase()
        if (!title.contains("deewana") && !title.contains("diwana")) return false
        val combined = "${track.title} ${track.artist} ${track.album}".lowercase()
        if (combined.contains("ali azmat") ||
            combined.contains("coke studio") ||
            combined.contains("social circus") ||
            combined.contains("sonu nigam")
        ) {
            return false
        }
        val hasSeriesHint = combined.contains("jo bachay hain sang samait lo") ||
            combined.contains("bachay hain sang") ||
            combined.contains("samait lo") ||
            combined.contains("netflix")
        val hasArtistHint = combined.contains("fawad khan") ||
            combined.contains("shae gill") ||
            (combined.contains("fawad") && combined.contains("shae"))
        return (hasSeriesHint || hasArtistHint) && isFullLengthPlayableTrack(track)
    }

    private fun normalizeNetflixDeewanaMetadata(track: TrackEntity): TrackEntity {
        val cleanAlbum = if (track.album.contains("Jo Bachay", ignoreCase = true) &&
            track.album.contains("Netflix", ignoreCase = true)
        ) {
            track.album
        } else {
            "Jo Bachay Hain Sang Samait Lo (Soundtrack from the Netflix Series)"
        }
        val cleanArtist = when {
            track.artist.contains("Fawad", ignoreCase = true) &&
                track.artist.contains("Shae", ignoreCase = true) -> track.artist
            track.artist.isBlank() || track.artist.equals("Artist", ignoreCase = true) ->
                "Fawad Khan, Shae Gill & Rohail Hyatt"
            else -> track.artist
        }
        val cleanGenre = if (track.genre.isBlank() ||
            track.genre.equals("Music", ignoreCase = true) ||
            track.genre.equals("Singer Hits", ignoreCase = true) ||
            track.genre.equals("Soundtrack", ignoreCase = true)
        ) {
            "Hindi"
        } else {
            track.genre
        }
        return track.copy(
            artist = cleanArtist,
            album = cleanAlbum,
            genre = cleanGenre,
            durationMs = if (track.durationMs >= MIN_FULL_SONG_SECONDS * 1000L) track.durationMs else 301_000L
        )
    }

    private suspend fun fetchNetflixDeewanaTrack(): TrackEntity? {
        val cached = cachedNetflixDeewana
        val now = System.currentTimeMillis()
        if (cached != null && isFullLengthPlayableTrack(cached) && now - netflixDeewanaCheckedAtMs < 30 * 60_000L) {
            return cached
        }
        if (cached == null && netflixDeewanaCheckedAtMs > 0L && now - netflixDeewanaCheckedAtMs < 90_000L) {
            return null
        }
        val resolved = coroutineScope {
            val qFull = "Deewana Jo Bachay Hain Sang Samait Lo"
            val qArtists = "Deewana Fawad Khan Shae Gill"
            val qAlbum = "Jo Bachay Hain Sang Samait Lo"
            val saavn1 = async { SaavnCatalogApi.searchSongs(qFull, "Hindi", "solstice", limit = 10, page = 1) }
            val saavn2 = async { SaavnCatalogApi.searchSongs(qArtists, "Hindi", "solstice", limit = 10, page = 1) }
            val saavn3 = async { SaavnCatalogApi.searchSongs(qAlbum, "Hindi", "solstice", limit = 12, page = 1) }
            val saavnAlbumsDef = async { SaavnCatalogApi.searchAlbums(qAlbum, "Hindi", "solstice", limit = 4, page = 1) }
            val audius1 = async { fetchAudiusSearch(qFull, "Hindi", "solstice", limit = 8) }
            val audius2 = async { fetchAudiusSearch(qArtists, "Hindi", "solstice", limit = 8) }
            val archive1 = async { fetchInternetArchiveFullSongs(qFull, "Hindi", "solstice", limit = 6) }
            val spotify1 = async { spotifyApi?.searchTracks(qFull, limit = 6).orEmpty() }

            val albumTracks = saavnAlbumsDef.await()
                .filter { it.title.contains("Jo Bachay", ignoreCase = true) || it.title.contains("Samait Lo", ignoreCase = true) }
                .flatMap { album ->
                    val rawId = album.id.removePrefix("saavn_album_")
                    SaavnCatalogApi.fetchAlbumTracks(rawId, album.title, album.localArtworkKey)
                }

            val directCandidates = (saavn1.await() +
                saavn2.await() +
                saavn3.await() +
                albumTracks +
                audius1.await() +
                audius2.await() +
                archive1.await())
                .filter { isNetflixDeewanaTrack(it) && it.streamUrl.startsWith("https://") }

            val directMatch = directCandidates.firstOrNull()?.let { normalizeNetflixDeewanaMetadata(it) }
            if (directMatch != null) {
                directMatch
            } else {
                val spotifyCandidate = spotify1.await().firstOrNull { isNetflixDeewanaTrack(it) }
                if (spotifyCandidate != null) {
                    val upgraded = resolvePlayableStreamForTrack(spotifyCandidate)
                    if (upgraded.streamUrl.startsWith("https://") && isFullLengthPlayableTrack(upgraded)) {
                        normalizeNetflixDeewanaMetadata(upgraded)
                    } else null
                } else null
            }
        }
        netflixDeewanaCheckedAtMs = System.currentTimeMillis()
        cachedNetflixDeewana = resolved
        return resolved
    }

    private fun isCompatibleStreamUpgrade(original: TrackEntity, candidate: TrackEntity): Boolean {
        if (!candidate.streamUrl.startsWith("https://")) return false
        if (!isFullLengthPlayableTrack(candidate)) return false
        val origTitle = lofiBaseTitleKey(original.title)
        val candTitle = lofiBaseTitleKey(candidate.title)
        if (origTitle.isBlank() || candTitle.isBlank()) return false
        val titleMatches = origTitle == candTitle ||
            candTitle.contains(origTitle) ||
            origTitle.contains(candTitle)
        if (!titleMatches) return false

        val origArtistTokens = original.artist.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 && it != "artist" && it != "feat" && it != "various" }
        val candCombined = "${candidate.artist} ${candidate.album} ${candidate.title}".lowercase()
        val artistMatches = if (origArtistTokens.isEmpty()) {
            true
        } else {
            origArtistTokens.any { candCombined.contains(it) }
        }
        if (!artistMatches) return false

        if (isNetflixDeewanaTrack(original) && !isNetflixDeewanaTrack(candidate)) {
            return false
        }
        return true
    }

    /**
     * Resolves a real full-length HTTPS audio stream (>= 60s) for Spotify tracks or legacy entries
     * using full-length catalogs (Saavn first, then Audius). Never falls back to 30-second previews.
     */
    suspend fun resolvePlayableStreamForTrack(track: TrackEntity): TrackEntity = withContext(Dispatchers.IO) {
        val rawId = track.id.removePrefix(LOFI_VERSION_ID_PREFIX)
        val isLegacyPreviewOrExternal = rawId.startsWith("dz_") ||
            rawId.startsWith("itunes_") ||
            rawId.startsWith("spotify_") ||
            !isFullLengthPlayableTrack(track)
        if (track.isOfflineAvailable || (!isLegacyPreviewOrExternal && track.streamUrl.startsWith("https://"))) {
            return@withContext track
        }
        val cleanTitle = track.title.replace("(Lo-Fi Version)", "", ignoreCase = true).trim()
        val query = "$cleanTitle ${track.artist.substringBefore(',').trim()}"
        val saavnMatch = SaavnCatalogApi.searchSongs(query, track.genre, track.localArtworkKey, limit = 8)
            .firstOrNull { isCompatibleStreamUpgrade(track, it) }
        if (saavnMatch != null && saavnMatch.streamUrl.startsWith("https://")) {
            return@withContext track.copy(
                streamUrl = saavnMatch.streamUrl,
                durationMs = saavnMatch.durationMs.coerceAtLeast(MIN_FULL_SONG_SECONDS * 1000L),
                artworkUrl = track.artworkUrl.ifBlank { saavnMatch.artworkUrl }
            )
        }
        val audiusMatch = fetchAudiusSearch(query, track.genre, track.localArtworkKey, limit = 6)
            .firstOrNull { isCompatibleStreamUpgrade(track, it) }
        if (audiusMatch != null && audiusMatch.streamUrl.startsWith("https://")) {
            return@withContext track.copy(
                streamUrl = audiusMatch.streamUrl,
                durationMs = audiusMatch.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(MIN_FULL_SONG_SECONDS * 1000L)
            )
        }
        // Never allow a 30-second preview stream to play
        track.copy(streamUrl = "")
    }

    /**
     * Suggests fresh, rotating full-length songs across Hindi, Bhojpuri, Punjabi,
     * Phonk, and Hip-Hop so every tap discovers new music.
     */
    suspend fun fetchSuggestedNewMusic(
        seed: Int,
        vibeFilter: String? = null,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet()
    ): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        val rotationPools = listOf(
            listOf(
                Triple("new hindi bollywood hit 2025", "New Hindi", "solstice"),
                Triple("old hindi 90s classic kishore kumar", "Old Hindi", "horizon"),
                Triple("punjabi latest hits diljit karan", "Punjabi", "solstice"),
                Triple("haryanvi hit song masoom sharma", "Haryanvi", "velvet"),
                Triple("bhojpuri new song pawan singh", "Bhojpuri", "aurora")
            ),
            listOf(
                Triple("hindi lofi romantic slowed", "Hindi", "horizon"),
                Triple("gurdas maan babbu maan punjabi", "Old Punjabi", "aurora"),
                Triple("sapna choudhary renuka panwar haryanvi", "Haryanvi", "velvet"),
                Triple("bhojpuri party khesari lal shilpi raj", "Bhojpuri", "aurora"),
                Triple("kumar sanu alka yagnik 90s", "Old Hindi", "solstice")
            ),
            listOf(
                Triple("vishal mishra jubin nautiyal hindi", "New Hindi", "solstice"),
                Triple("dhanda nyoliwala khasa aala chahar", "Haryanvi", "velvet"),
                Triple("sidhu moose wala shubh punjabi", "Punjabi", "solstice"),
                Triple("manoj tiwari sharda sinha bhojpuri", "Old Bhojpuri", "aurora"),
                Triple("kgf vikram leo anirudh bgm", "Superhit BGM", "velvet")
            ),
            listOf(
                Triple("shreya ghoshal sonu nigam bollywood", "Hindi", "solstice"),
                Triple("ap dhillon arjan dhillon punjabi", "Punjabi", "aurora"),
                Triple("gulzaar chhaniwala sumit goswami", "Haryanvi", "velvet"),
                Triple("neelkamal singh ritesh pandey bhojpuri", "Bhojpuri", "aurora"),
                Triple("mohammed rafi lata mangeshkar classic", "Old Hindi", "horizon")
            )
        )

        val saavnPage = (Math.abs(seed) / 4) + 1
        val queries = if (!vibeFilter.isNullOrBlank() && vibeFilter != "All Mix") {
            when (vibeFilter) {
                "2026 New" -> listOf(
                    Triple("new hindi song 2026", "2026 Hindi", "solstice"),
                    Triple("new punjabi haryanvi 2026", "2026 Regional", "velvet"),
                    Triple("trending billboard global hits 2026", "2026 Global", "aurora")
                )
                "50s–90s Gold" -> listOf(
                    Triple("1950s 1960s 1970s kishore rafi lata", "Golden Era", "horizon"),
                    Triple("80s 90s kumar sanu alka udit", "90s Gold", "solstice"),
                    Triple("old punjabi bhojpuri classic folk", "Old Classic", "aurora")
                )
                "2000s Hits" -> listOf(
                    Triple("2000s bollywood kk atif mohit", "2000s Hindi", "solstice"),
                    Triple("2010s bollywood punjabi superhits", "2010s Hits", "aurora"),
                    Triple("2000s english rock pop hits", "2000s Global", "horizon")
                )
                "Romantic" -> listOf(
                    Triple("hindi romantic love song 2026", "Romantic", "solstice"),
                    Triple("arijit shreya romantic melody", "Romantic", "solstice"),
                    Triple("90s evergreen romantic songs", "Romantic", "horizon")
                )
                "Sad & Soul" -> listOf(
                    Triple("hindi sad heartbreak song 2026", "Sad & Soul", "horizon"),
                    Triple("b praak arijit emotional song", "Sad & Soul", "horizon"),
                    Triple("mukesh jagjit singh sad classic", "Sad & Soul", "horizon")
                )
                "Party DJ" -> listOf(
                    Triple("bollywood punjabi party dj 2026", "Party DJ", "velvet"),
                    Triple("wedding dance club remix 2026", "Party DJ", "velvet"),
                    Triple("haryanvi bhojpuri dj hits", "Party DJ", "aurora")
                )
                "English Global" -> listOf(
                    Triple("english pop hits 2026", "Global", "aurora"),
                    Triple("the weeknd taylor swift ed sheeran", "Global", "solstice"),
                    Triple("michael jackson queen coldplay", "Global Classic", "horizon")
                )
                "Regional" -> listOf(
                    Triple("marathi gujarati hit song 2026", "Regional", "solstice"),
                    Triple("rajasthani bengali pahadi hits", "Regional", "aurora"),
                    Triple("odia assamese folk hits", "Regional", "horizon")
                )
                "Gym Boost" -> listOf(
                    Triple("gym workout motivation 2026", "Gym Boost", "velvet"),
                    Triple("phonk hardstyle gym bass", "Gym Boost", "velvet"),
                    Triple("punjabi haryanvi workout pump", "Gym Boost", "velvet")
                )
                "New Hindi" -> listOf(
                    Triple("new hindi song 2026", "New Hindi", "solstice"),
                    Triple("arijit singh vishal mishra hindi 2026", "New Hindi", "solstice"),
                    Triple("latest bollywood romantic 2025 2026", "New Hindi", "solstice")
                )
                "Old Hindi" -> listOf(
                    Triple("old hindi 60s 70s 90s classic", "Old Hindi", "horizon"),
                    Triple("kishore kumar mohammed rafi classic", "Old Hindi", "horizon"),
                    Triple("kumar sanu alka yagnik udit narayan", "Old Hindi", "horizon")
                )
                "Bhojpuri" -> listOf(
                    Triple("pawan singh khesari lal bhojpuri 2026", "Bhojpuri", "aurora"),
                    Triple("neelkamal singh shilpi raj bhojpuri", "Bhojpuri", "aurora"),
                    Triple("manoj tiwari sharda sinha bhojpuri", "Bhojpuri", "aurora")
                )
                "Punjabi" -> listOf(
                    Triple("diljit karan aujla punjabi 2026", "Punjabi", "solstice"),
                    Triple("sidhu moose wala shubh punjabi", "Punjabi", "solstice"),
                    Triple("gurdas maan babbu maan punjabi", "Punjabi", "solstice")
                )
                "Haryanvi" -> listOf(
                    Triple("masoom sharma dhanda nyoliwala haryanvi 2026", "Haryanvi", "velvet"),
                    Triple("sapna choudhary renuka panwar haryanvi", "Haryanvi", "velvet"),
                    Triple("gulzaar chhaniwala sumit goswami haryanvi", "Haryanvi", "velvet")
                )
                "South" -> listOf(
                    Triple("anirudh tamil telugu hits 2026", "South", "aurora"),
                    Triple("sid sriram devi sri prasad south", "South", "aurora"),
                    Triple("ilayaraja a r rahman tamil", "South", "aurora")
                )
                "Superhit BGM" -> listOf(
                    Triple("kgf vikram leo bgm", "Superhit BGM", "velvet"),
                    Triple("salaar jailer pushpa 2 bgm", "Superhit BGM", "velvet"),
                    Triple("baahubali rrr animal bgm", "Superhit BGM", "velvet")
                )
                "Lo-Fi" -> listOf(
                    Triple("arijit singh lofi slowed", "Lo-Fi", "horizon"),
                    Triple("hindi bollywood lofi slowed", "Lo-Fi", "horizon"),
                    Triple("punjabi old hindi lofi chill", "Lo-Fi", "horizon")
                )
                "Phonk" -> listOf(
                    Triple("phonk drift 2026", "Phonk", "velvet"),
                    Triple("brazilian phonk bass", "Phonk", "velvet"),
                    Triple("cowbell dark phonk", "Phonk", "velvet")
                )
                "Hip-Hop" -> listOf(
                    Triple("desi hip hop 2026", "Hip-Hop", "velvet"),
                    Triple("divine krishna seedhe maut rap", "Hip-Hop", "velvet"),
                    Triple("hip hop rap beats", "Hip-Hop", "velvet")
                )
                else -> listOf(Triple(vibeFilter, vibeFilter, "aurora"))
            }
        } else {
            rotationPools[Math.abs(seed) % rotationPools.size]
        }

        val buckets = coroutineScope {
            queries.map { (q, genre, art) ->
                async {
                    val saavn = SaavnCatalogApi.searchSongs(q, genre, art, limit = 12, page = saavnPage)
                    val audius = if (saavn.size < 6) fetchAudiusSearch(q, genre, art, limit = 8) else emptyList()
                    saavn + audius
                }
            }.awaitAll()
        }
        val interleaved = interleaveLists(buckets).filter { isFullLengthPlayableTrack(it) }
        var unique = TrackDeduplicator.deduplicate(
            tracks = interleaved,
            excludeIds = excludeIds,
            excludeTitleKeys = excludeTitleKeys
        )
        if (unique.size < 8) {
            // Try page + 1 for even more fresh songs before relaxing exclusions
            val extra = coroutineScope {
                queries.map { (q, genre, art) ->
                    async { SaavnCatalogApi.searchSongs(q, genre, art, limit = 12, page = saavnPage + 1) }
                }.awaitAll()
            }
            unique = TrackDeduplicator.deduplicate(
                tracks = interleaved + interleaveLists(extra).filter { isFullLengthPlayableTrack(it) },
                excludeIds = excludeIds,
                excludeTitleKeys = excludeTitleKeys
            )
        }
        Result.success(unique.take(24))
    }

    /**
     * Fetches curated trending recommended songs tailored specifically to the active Home section
     * (Hindi, Bhojpuri, Punjabi, Haryanvi, Bollywood, South, All Songs, etc.) so every section on
     * Home showcases a live Trending Recommended shelf.
     */
    suspend fun fetchCategoryTrendingRecommended(
        category: MusicCategory,
        refreshSeed: Int = 0,
        excludeIds: Set<String> = emptySet(),
        excludeTitleKeys: Set<String> = emptySet()
    ): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        val pools: List<List<Triple<String, String, String>>> = when (category) {
            MusicCategory.HINDI -> listOf(
                listOf(
                    Triple("new hindi song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Hindi Trending", "solstice"),
                    Triple("arijit singh vishal mishra ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Hindi Trending", "solstice"),
                    Triple("viral bollywood reels hit ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Hindi Trending", "aurora")
                ),
                listOf(
                    Triple("shreya ghoshal jubin nautiyal 2026", "Hindi Trending", "solstice"),
                    Triple("sachin jigar tanishk hindi hit 2026", "Hindi Trending", "aurora"),
                    Triple("hindi romantic trending 2026", "Hindi Trending", "horizon")
                ),
                listOf(
                    Triple("pritam mithoon hindi top hits", "Hindi Trending", "velvet"),
                    Triple("arman malik darshan raval hindi 2026", "Hindi Trending", "solstice"),
                    Triple("hindi party blockbuster songs 2025", "Hindi Trending", "aurora")
                )
            )
            MusicCategory.BHOJPURI -> listOf(
                listOf(
                    Triple("new bhojpuri song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Bhojpuri", "aurora"),
                    Triple("pawan singh khesari lal ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Bhojpuri", "aurora"),
                    Triple("neelkamal singh shilpi raj bhojpuri ${CurrentMonthCatalogInfo.year}", "Bhojpuri", "solstice")
                ),
                listOf(
                    Triple("arvind akela kallu bhojpuri hit 2026", "Bhojpuri", "aurora"),
                    Triple("ritesh pandey samar singh bhojpuri 2026", "Bhojpuri", "velvet"),
                    Triple("bhojpuri dj viral song 2026", "Bhojpuri", "aurora")
                ),
                listOf(
                    Triple("pramod premi anupama yadav bhojpuri", "Bhojpuri", "solstice"),
                    Triple("ankush raja gunjan singh bhojpuri 2026", "Bhojpuri", "aurora"),
                    Triple("bhojpuri romantic superhit 2025", "Bhojpuri", "horizon")
                )
            )
            MusicCategory.PUNJABI -> listOf(
                listOf(
                    Triple("new punjabi song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Punjabi", "solstice"),
                    Triple("diljit dosanjh karan aujla ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Punjabi", "solstice"),
                    Triple("shubh ap dhillon cheema y punjabi ${CurrentMonthCatalogInfo.year}", "Punjabi", "velvet")
                ),
                listOf(
                    Triple("sidhu moose wala arjan dhillon punjabi", "Punjabi", "solstice"),
                    Triple("guru randhawa harnoor punjabi 2026", "Punjabi", "aurora"),
                    Triple("navaan sandhu talwiinder punjabi 2026", "Punjabi", "velvet")
                ),
                listOf(
                    Triple("ammy virk gippy grewal punjabi 2026", "Punjabi", "aurora"),
                    Triple("jordan sandhu prem dhillon punjabi", "Punjabi", "velvet"),
                    Triple("punjabi bhangra party hits 2025", "Punjabi", "solstice")
                )
            )
            MusicCategory.HARYANVI -> listOf(
                listOf(
                    Triple("new haryanvi song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Haryanvi", "velvet"),
                    Triple("masoom sharma dhanda nyoliwala ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Haryanvi", "velvet"),
                    Triple("khasa aala chahar renuka panwar haryanvi ${CurrentMonthCatalogInfo.year}", "Haryanvi", "aurora")
                ),
                listOf(
                    Triple("sapna choudhary pranjal dahiya haryanvi 2026", "Haryanvi", "velvet"),
                    Triple("gulzaar chhaniwala sumit goswami haryanvi", "Haryanvi", "velvet"),
                    Triple("ajay hooda raju punjabi hit", "Haryanvi", "solstice")
                ),
                listOf(
                    Triple("kp kundu amanraj gill haryanvi 2026", "Haryanvi", "velvet"),
                    Triple("md kd vijay varma haryanvi hit", "Haryanvi", "aurora"),
                    Triple("haryanvi dj dance superhit 2025", "Haryanvi", "solstice")
                )
            )
            MusicCategory.BOLLYWOOD -> listOf(
                listOf(
                    Triple("new bollywood song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Bollywood", "solstice"),
                    Triple("latest bollywood movie songs ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Bollywood", "aurora"),
                    Triple("pritam arijit bollywood superhit", "Bollywood", "solstice")
                ),
                listOf(
                    Triple("top bollywood dance songs 2025 2026", "Bollywood", "velvet"),
                    Triple("vishal shekhar amit trivedi bollywood", "Bollywood", "aurora"),
                    Triple("bollywood chartbusters love hits", "Bollywood", "solstice")
                ),
                listOf(
                    Triple("shankar ehsaan loy bollywood hits", "Bollywood", "horizon"),
                    Triple("latest hindi film album songs 2026", "Bollywood", "solstice"),
                    Triple("bollywood party hits badshah diljit", "Bollywood", "velvet")
                )
            )
            MusicCategory.SOUTH_SONGS -> listOf(
                listOf(
                    Triple("new tamil telugu song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "South", "aurora"),
                    Triple("anirudh ravichander trending ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "South", "velvet"),
                    Triple("devi sri prasad sid sriram south hit", "South", "aurora")
                ),
                listOf(
                    Triple("thaman s ar rahman tamil telugu 2026", "South", "solstice"),
                    Triple("yuvan shankar raja gv prakash hits", "South", "velvet"),
                    Triple("kannada malayalam trending songs 2026", "South", "aurora")
                ),
                listOf(
                    Triple("vijay devarakonda allu arjun hit songs", "South", "velvet"),
                    Triple("dhanush vijay tamil superhits", "South", "solstice"),
                    Triple("south indian mass bgm songs 2025", "South", "aurora")
                )
            )
            MusicCategory.OLD_HINDI -> listOf(
                listOf(
                    Triple("evergreen 90s hindi superhit", "Old Hindi", "horizon"),
                    Triple("kishore kumar mohammed rafi top hits", "Old Hindi", "horizon"),
                    Triple("kumar sanu alka yagnik udit narayan", "Old Hindi", "solstice")
                ),
                listOf(
                    Triple("lata mangeshkar asha bhosle classic", "Old Hindi", "horizon"),
                    Triple("mukesh r d burman evergreen hindi", "Old Hindi", "solstice"),
                    Triple("80s 90s bollywood romantic hits", "Old Hindi", "horizon")
                ),
                listOf(
                    Triple("sonu nigam abhijeet 90s bollywood", "Old Hindi", "solstice"),
                    Triple("old hindi sad classic hits", "Old Hindi", "horizon"),
                    Triple("retro bollywood golden melodies", "Old Hindi", "aurora")
                )
            )
            MusicCategory.ROMANTIC -> listOf(
                listOf(
                    Triple("new hindi romantic song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Romantic", "solstice"),
                    Triple("arijit shreya romantic ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Romantic", "solstice"),
                    Triple("atif aslam mohit chauhan love hits", "Romantic", "horizon")
                ),
                listOf(
                    Triple("jubin nautiyal palak muchhal romantic", "Romantic", "solstice"),
                    Triple("armann malik tulsi kumar love song", "Romantic", "aurora"),
                    Triple("vishal mishra siddharth mahadevan love", "Romantic", "horizon")
                ),
                listOf(
                    Triple("bollywood monsoon romantic hits 2025", "Romantic", "solstice"),
                    Triple("rahat fateh ali khan romantic songs", "Romantic", "horizon"),
                    Triple("latest hindi couple love songs 2026", "Romantic", "aurora")
                )
            )
            MusicCategory.SAD_HEARTBREAK -> listOf(
                listOf(
                    Triple("new hindi sad song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Sad & Soul", "horizon"),
                    Triple("b praak arijit emotional ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Sad & Soul", "horizon"),
                    Triple("best heartbreak songs bollywood", "Sad & Soul", "velvet")
                ),
                listOf(
                    Triple("jaani bpraak sad punjabi hindi", "Sad & Soul", "horizon"),
                    Triple("darshan raval jubin heartbreak 2026", "Sad & Soul", "velvet"),
                    Triple("kk emraan hashmi emotional hits", "Sad & Soul", "horizon")
                ),
                listOf(
                    Triple("arijit singh soulful sad collection", "Sad & Soul", "horizon"),
                    Triple("bewafa dard bhare hindi songs", "Sad & Soul", "velvet"),
                    Triple("late night emotional hindi hits", "Sad & Soul", "aurora")
                )
            )
            MusicCategory.PARTY_DJ -> listOf(
                listOf(
                    Triple("new party dj song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Party DJ", "velvet"),
                    Triple("bollywood punjabi club dance ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Party DJ", "velvet"),
                    Triple("wedding dj superhits india 2026", "Party DJ", "aurora")
                ),
                listOf(
                    Triple("yo yo honey singh badshah party 2026", "Party DJ", "velvet"),
                    Triple("dj chetas bollywood mashup remix", "Party DJ", "aurora"),
                    Triple("diljit guru randhawa dance hits", "Party DJ", "solstice")
                ),
                listOf(
                    Triple("new year club bass dj songs", "Party DJ", "velvet"),
                    Triple("neha kakkar mika singh party hits", "Party DJ", "aurora"),
                    Triple("punjabi bhojpuri dj floor hits", "Party DJ", "velvet")
                )
            )
            MusicCategory.GHAZAL_RETRO -> listOf(
                listOf(
                    Triple("jagjit singh best ghazal", "Ghazal", "horizon"),
                    Triple("pankaj udhas mehdi hassan ghazal", "Ghazal", "horizon"),
                    Triple("ghulam ali classic ghazal", "Ghazal", "aurora")
                ),
                listOf(
                    Triple("chitra singh jagjit live ghazal", "Ghazal", "horizon"),
                    Triple("talat aziz anup jalota ghazal", "Ghazal", "aurora"),
                    Triple("nusrat fateh ali khan sufi ghazal", "Ghazal", "horizon")
                )
            )
            MusicCategory.SUPERHIT_BGM -> listOf(
                listOf(
                    Triple("pushpa 2 salaar animal bgm", "Superhit BGM", "velvet"),
                    Triple("kgf vikram leo mass bgm", "Superhit BGM", "velvet"),
                    Triple("jailer baahubali rrr bgm", "Superhit BGM", "aurora")
                ),
                listOf(
                    Triple("kalki 2898 ad devara mass bgm", "Superhit BGM", "velvet"),
                    Triple("jawan pathaan mass theme bgm", "Superhit BGM", "aurora"),
                    Triple("anirudh ravi basrur mass bgm", "Superhit BGM", "velvet")
                )
            )
            MusicCategory.LOFI_ALL, MusicCategory.CHILL -> listOf(
                listOf(
                    Triple("trending hindi lofi slowed reverb 2026", "Lo-Fi", "horizon"),
                    Triple("arijit singh lofi chill", "Lo-Fi", "horizon"),
                    Triple("punjabi chill lofi slowed", "Lo-Fi", "aurora")
                ),
                listOf(
                    Triple("hindi midnight slowed reverb mix", "Lo-Fi", "horizon"),
                    Triple("atif aslam lofi slowed reverb", "Lo-Fi", "aurora"),
                    Triple("bollywood acoustic chill vibes", "Lo-Fi", "horizon")
                ),
                listOf(
                    Triple("kk pritam lofi slowed reverb", "Lo-Fi", "horizon"),
                    Triple("talwiinder anuv jain chill lofi", "Lo-Fi", "aurora"),
                    Triple("rainy night hindi lofi beats", "Lo-Fi", "horizon")
                )
            )
            MusicCategory.ENGLISH_GLOBAL -> listOf(
                listOf(
                    Triple("new english pop song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Global", "aurora"),
                    Triple("the weeknd sabrina carpenter ed sheeran ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Global", "solstice"),
                    Triple("billboard global top hits ${CurrentMonthCatalogInfo.year}", "Global", "velvet")
                ),
                listOf(
                    Triple("billie eilish dua lipa taylor swift 2026", "Global", "aurora"),
                    Triple("bruno mars lady gaga charlie puth hits", "Global", "solstice"),
                    Triple("coldplay imagine dragons top pop", "Global", "velvet")
                ),
                listOf(
                    Triple("justin bieber shawn mendes pop hits", "Global", "aurora"),
                    Triple("post malone drake trending global", "Global", "velvet"),
                    Triple("viral english reels pop 2025 2026", "Global", "solstice")
                )
            )
            MusicCategory.REGIONAL_MIX -> listOf(
                listOf(
                    Triple("new marathi gujarati song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Regional", "solstice"),
                    Triple("rajasthani bengali trending ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Regional", "aurora"),
                    Triple("pahadi odia assamese folk hits", "Regional", "horizon")
                ),
                listOf(
                    Triple("ajay atul marathi superhits", "Regional", "solstice"),
                    Triple("jignesh kaviraj kinjal dave gujarati", "Regional", "aurora"),
                    Triple("arijit singh bengali modern songs", "Regional", "horizon")
                )
            )
            MusicCategory.WORKOUT_GYM -> listOf(
                listOf(
                    Triple("gym workout motivation 2026", "Gym Boost", "velvet"),
                    Triple("punjabi haryanvi gym workout", "Gym Boost", "velvet"),
                    Triple("phonk bass workout pump", "Gym Boost", "velvet")
                ),
                listOf(
                    Triple("sidhu moose wala shubh gym hits", "Gym Boost", "velvet"),
                    Triple("bhaag milkha bhaag sultan motivation", "Gym Boost", "solstice"),
                    Triple("english workout running energy hits", "Gym Boost", "aurora")
                )
            )
            MusicCategory.PHONK -> listOf(
                listOf(
                    Triple("phonk trending 2026", "Phonk", "velvet"),
                    Triple("brazilian phonk bass", "Phonk", "velvet"),
                    Triple("drift phonk kordhell", "Phonk", "velvet")
                ),
                listOf(
                    Triple("slowed brazilian phonk montage", "Phonk", "velvet"),
                    Triple("aggressive gym phonk beats", "Phonk", "aurora"),
                    Triple("night drive memphis phonk", "Phonk", "velvet")
                )
            )
            MusicCategory.HIP_HOP -> listOf(
                listOf(
                    Triple("desi hip hop trending 2026", "Hip-Hop", "velvet"),
                    Triple("divine krsna seedhe maut 2026", "Hip-Hop", "velvet"),
                    Triple("badshah raftaar rap hits", "Hip-Hop", "aurora")
                ),
                listOf(
                    Triple("mc stan emiway bantai ikka rap", "Hip-Hop", "velvet"),
                    Triple("hanumankind king karma desi rap", "Hip-Hop", "aurora"),
                    Triple("panther bella paradox hip hop", "Hip-Hop", "velvet")
                )
            )
            MusicCategory.ALL_SONGS, MusicCategory.LATEST_HITS, MusicCategory.FULL_MIXES -> listOf(
                listOf(
                    Triple("new hindi song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Hindi Trending", "solstice"),
                    Triple("new punjabi song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Punjabi Trending", "solstice"),
                    Triple("new bhojpuri song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Bhojpuri Trending", "aurora"),
                    Triple("new haryanvi song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Haryanvi Trending", "velvet")
                ),
                listOf(
                    Triple("viral reels songs india ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Viral Trending", "aurora"),
                    Triple("shubh ap dhillon punjabi ${CurrentMonthCatalogInfo.year}", "Punjabi Trending", "velvet"),
                    Triple("neelkamal shilpi raj bhojpuri ${CurrentMonthCatalogInfo.year}", "Bhojpuri Trending", "aurora"),
                    Triple("arijit shreya hindi superhit ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Hindi Trending", "solstice")
                ),
                listOf(
                    Triple("anirudh south indian trending ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "South Trending", "aurora"),
                    Triple("sachin jigar tanishk bollywood ${CurrentMonthCatalogInfo.year}", "Bollywood Trending", "solstice"),
                    Triple("badshah honey singh party hits ${CurrentMonthCatalogInfo.monthQueryShort} ${CurrentMonthCatalogInfo.year}", "Party Trending", "velvet"),
                    Triple("new english pop song ${CurrentMonthCatalogInfo.monthQueryFull} ${CurrentMonthCatalogInfo.year}", "Global Trending", "aurora")
                ),
                listOf(
                    Triple("jubin nautiyal darshan raval ${CurrentMonthCatalogInfo.year}", "Hindi Trending", "solstice"),
                    Triple("sidhu moose wala arjan dhillon", "Punjabi Trending", "velvet"),
                    Triple("khasa aala chahar haryanvi hit", "Haryanvi Trending", "aurora"),
                    Triple("vishal mishra romantic bollywood", "Romantic Trending", "horizon")
                )
            )
        }

        val absSeed = kotlin.math.abs(refreshSeed)
        val primaryPoolIdx = absSeed % pools.size
        val saavnPage = ((absSeed / pools.size) % 5) + 1

        suspend fun fetchPool(poolIdx: Int, pageNum: Int): List<List<TrackEntity>> = coroutineScope {
            pools[poolIdx].map { (q, genre, art) ->
                async {
                    val saavn = SaavnCatalogApi.searchSongs(q, genre, art, limit = 16, page = pageNum)
                    val audius = if (saavn.size < 6) fetchAudiusSearch(q, genre, art, limit = 8) else emptyList()
                    TrackCategoryMatcher.filterNonBhakti(saavn + audius).filter { isFullLengthPlayableTrack(it) }
                }
            }.awaitAll()
        }

        val includeFeaturedDeewana = category in setOf(
            MusicCategory.ALL_SONGS,
            MusicCategory.LATEST_HITS,
            MusicCategory.HINDI,
            MusicCategory.ROMANTIC,
            MusicCategory.BOLLYWOOD
        )

        var featuredDeewana: TrackEntity? = null
        val primaryBuckets: List<List<TrackEntity>>
        coroutineScope {
            val featuredDef = if (includeFeaturedDeewana) {
                async { fetchNetflixDeewanaTrack() }
            } else null
            primaryBuckets = fetchPool(primaryPoolIdx, saavnPage)
            featuredDeewana = featuredDef?.await()
        }

        val deewana = featuredDeewana
        val baseInterleaved = interleaveLists(primaryBuckets)
        var interleaved = if (deewana != null) {
            listOf(deewana) + baseInterleaved
        } else {
            baseInterleaved
        }
        var unique = TrackDeduplicator.deduplicate(
            tracks = interleaved,
            excludeIds = excludeIds,
            excludeTitleKeys = excludeTitleKeys
        )

        // If most results on this page were already seen, pull a secondary rotated pool & page immediately
        if (unique.size < 8) {
            val secondaryPoolIdx = (primaryPoolIdx + 1) % pools.size
            val secondaryPage = ((saavnPage + 1) % 4) + 1
            val secondaryBuckets = fetchPool(secondaryPoolIdx, secondaryPage)
            val combinedInterleaved = interleaveLists(primaryBuckets + secondaryBuckets)
            interleaved = if (deewana != null) {
                listOf(deewana) + combinedInterleaved
            } else {
                combinedInterleaved
            }
            unique = TrackDeduplicator.deduplicate(
                tracks = interleaved,
                excludeIds = excludeIds,
                excludeTitleKeys = excludeTitleKeys
            )
        }

        // Guarantee non-empty refreshed selection on infinite repeated taps
        val finalPool = if (unique.isNotEmpty()) {
            unique
        } else {
            TrackDeduplicator.deduplicate(tracks = interleaved)
        }
        val seedRandom = kotlin.random.Random(absSeed.toLong() * 7919L + System.nanoTime())
        val shuffledPool = finalPool.shuffled(seedRandom)
        val resultTracks = if (refreshSeed == 0 && deewana != null) {
            val match = finalPool.firstOrNull { it.id == deewana.id }
            if (match != null) {
                listOf(match) + shuffledPool.filterNot { it.id == match.id }.take(19)
            } else {
                shuffledPool.take(20)
            }
        } else {
            shuffledPool.take(20)
        }
        Result.success(resultTracks)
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
        val now = System.currentTimeMillis()
        val cached = textResponseCache[endpoint]
        if (cached != null && (now - cached.first) < TEXT_CACHE_TTL_MS) {
            return cached.second
        }

        val maxAttempts = 2
        for (attempt in 0 until maxAttempts) {
            var currentUrl = endpoint
            var failedTransient = false
            repeat(4) {
                var connection: HttpURLConnection? = null
                try {
                    connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = if (attempt == 0) 14_000 else 20_000
                        readTimeout = if (attempt == 0) 20_000 else 26_000
                        instanceFollowRedirects = false
                        setRequestProperty("Accept", "application/json")
                        setRequestProperty("User-Agent", "AuraPlay/1.0 Android")
                    }
                    val code = connection.responseCode
                    if (code in 301..308) {
                        val location = connection.getHeaderField("Location") ?: return@repeat
                        if (!location.startsWith("https://")) return@repeat
                        currentUrl = location
                    } else if (code in 200..299) {
                        val body = connection.inputStream.bufferedReader().use { it.readText() }
                        if (textResponseCache.size >= MAX_TEXT_CACHE_ENTRIES) {
                            val oldest = textResponseCache.entries.minByOrNull { it.value.first }?.key
                            if (oldest != null) textResponseCache.remove(oldest)
                        }
                        textResponseCache[endpoint] = System.currentTimeMillis() to body
                        return body
                    } else {
                        return cached?.second
                    }
                } catch (_: Exception) {
                    failedTransient = true
                    return@repeat
                } finally {
                    connection?.disconnect()
                }
            }
            if (!failedTransient) break
            if (attempt == 0) {
                try {
                    Thread.sleep(250L)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
        return cached?.second
    }
}
