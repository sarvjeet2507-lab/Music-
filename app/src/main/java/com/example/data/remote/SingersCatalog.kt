package com.example.data.remote

import com.example.data.local.TrackEntity
import com.example.data.local.TrackSourceType
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

enum class SingerGroup(val label: String) {
    ALL("All Singers"),
    BOLLYWOOD("Hindi & Bollywood"),
    OLD_CLASSICS("50s–90s Gold"),
    PUNJABI("Punjabi"),
    HARYANVI("Haryanvi"),
    BHOJPURI("Bhojpuri"),
    SOUTH("South & BGM"),
    BHAKTI_SUFI("Bhakti & Sufi"),
    REGIONAL("Regional"),
    LOFI("Lo-Fi"),
    HIP_HOP("Hip-Hop"),
    GLOBAL("Global")
}

data class MusicArtist(
    val id: String,
    val name: String,
    val category: String,
    val group: SingerGroup,
    val imageUrl: String = "",
    val localArtworkKey: String = "solstice",
    val followersLabel: String = "",
    val deezerArtistId: Long? = null,
    val spotifyArtistId: String? = null,
    val tracks: List<TrackEntity> = emptyList(),
    val lofiTracks: List<TrackEntity> = emptyList(),
    val albums: List<MusicAlbum> = emptyList()
)

/**
 * Curated all-singers roster + universal mainstream catalog lookup via the official
 * Deezer Public REST API & iTunes Search API (zero API key required), ensuring every
 * Bollywood, Hindi, Punjabi, Bhojpuri, Hip-Hop, Lo-Fi, and Global singer is immediately searchable
 * and playable alongside Audius full-length streams and Spotify Web API.
 */
object SingersCatalog {

    val featuredSingers: List<MusicArtist> = listOf(
        // Bollywood & Hindi Legends + Top Stars
        MusicArtist("singer_arijit", "Arijit Singh", "Bollywood • Lo-Fi King", SingerGroup.BOLLYWOOD, localArtworkKey = "solstice"),
        MusicArtist("singer_shreya", "Shreya Ghoshal", "Bollywood • Melody", SingerGroup.BOLLYWOOD, localArtworkKey = "aurora"),
        MusicArtist("singer_atif", "Atif Aslam", "Hindi • Soul & Lo-Fi", SingerGroup.BOLLYWOOD, localArtworkKey = "horizon"),
        MusicArtist("singer_sonu", "Sonu Nigam", "Bollywood Classic", SingerGroup.BOLLYWOOD, localArtworkKey = "solstice"),
        MusicArtist("singer_jubin", "Jubin Nautiyal", "Romantic • Lo-Fi", SingerGroup.LOFI, localArtworkKey = "horizon"),
        MusicArtist("singer_darshan", "Darshan Raval", "Indie Hindi • Lo-Fi", SingerGroup.LOFI, localArtworkKey = "aurora"),
        MusicArtist("singer_kk", "KK", "Evergreen Hindi", SingerGroup.BOLLYWOOD, localArtworkKey = "velvet"),
        MusicArtist("singer_pritam", "Pritam", "Bollywood Hits", SingerGroup.BOLLYWOOD, localArtworkKey = "solstice"),
        MusicArtist("singer_arrahman", "A. R. Rahman", "Master Composer", SingerGroup.BOLLYWOOD, localArtworkKey = "aurora"),
        MusicArtist("singer_armaan", "Armaan Malik", "Bollywood Pop", SingerGroup.BOLLYWOOD, localArtworkKey = "horizon"),
        MusicArtist("singer_vishal", "Vishal Mishra", "Hindi Soul", SingerGroup.LOFI, localArtworkKey = "solstice"),
        MusicArtist("singer_neha", "Neha Kakkar", "Bollywood Party", SingerGroup.BOLLYWOOD, localArtworkKey = "velvet"),
        MusicArtist("singer_mohit", "Mohit Chauhan", "Acoustic • Lo-Fi", SingerGroup.LOFI, localArtworkKey = "horizon"),
        // Old Hindi & Golden Classic Legends
        MusicArtist("singer_kishore", "Kishore Kumar", "Old Hindi • Golden Classic", SingerGroup.OLD_CLASSICS, localArtworkKey = "solstice"),
        MusicArtist("singer_lata", "Lata Mangeshkar", "Old Hindi • Timeless Legend", SingerGroup.OLD_CLASSICS, localArtworkKey = "aurora"),
        MusicArtist("singer_rafi", "Mohammed Rafi", "Old Hindi • Evergreen", SingerGroup.OLD_CLASSICS, localArtworkKey = "solstice"),
        MusicArtist("singer_mukesh", "Mukesh", "Old Hindi • Soul Classic", SingerGroup.OLD_CLASSICS, localArtworkKey = "horizon"),
        MusicArtist("singer_asha", "Asha Bhosle", "Old Hindi • Retro Queen", SingerGroup.OLD_CLASSICS, localArtworkKey = "aurora"),
        MusicArtist("singer_udit", "Udit Narayan", "90s Old Hindi • Melody", SingerGroup.OLD_CLASSICS, localArtworkKey = "solstice"),
        MusicArtist("singer_alka", "Alka Yagnik", "90s Old Hindi • Bollywood", SingerGroup.OLD_CLASSICS, localArtworkKey = "solstice"),
        MusicArtist("singer_kumar_sanu", "Kumar Sanu", "90s Old Hindi • Romantic", SingerGroup.OLD_CLASSICS, localArtworkKey = "horizon"),
        MusicArtist("singer_jagjit", "Jagjit Singh", "Old Hindi • Ghazal Legend", SingerGroup.OLD_CLASSICS, localArtworkKey = "horizon"),
        MusicArtist("singer_anuv", "Anuv Jain", "New Hindi Lo-Fi • Acoustic", SingerGroup.LOFI, localArtworkKey = "horizon"),

        // Punjabi (New & Old Legends) & Desi Hip-Hop Stars
        MusicArtist("singer_sidhu", "Sidhu Moose Wala", "New Punjabi Legend", SingerGroup.PUNJABI, localArtworkKey = "velvet"),
        MusicArtist("singer_diljit", "Diljit Dosanjh", "New Punjabi Global", SingerGroup.PUNJABI, localArtworkKey = "solstice"),
        MusicArtist("singer_karan", "Karan Aujla", "New Punjabi • Hip-Hop", SingerGroup.PUNJABI, localArtworkKey = "velvet"),
        MusicArtist("singer_ap_dhillon", "AP Dhillon", "New Punjabi • Lo-Fi", SingerGroup.PUNJABI, localArtworkKey = "horizon"),
        MusicArtist("singer_shubh", "Shubh", "New Punjabi Bass", SingerGroup.PUNJABI, localArtworkKey = "velvet"),
        MusicArtist("singer_arjan", "Arjan Dhillon", "New Punjabi • Folk", SingerGroup.PUNJABI, localArtworkKey = "solstice"),
        MusicArtist("singer_gurdas", "Gurdas Maan", "Old Punjabi Legend", SingerGroup.PUNJABI, localArtworkKey = "aurora"),
        MusicArtist("singer_babbu", "Babbu Maan", "Old & New Punjabi Icon", SingerGroup.PUNJABI, localArtworkKey = "solstice"),
        MusicArtist("singer_chamkila", "Amar Singh Chamkila", "Old Punjabi Classic", SingerGroup.PUNJABI, localArtworkKey = "horizon"),
        MusicArtist("singer_jazzyb", "Jazzy B", "Old Punjabi Bhangra", SingerGroup.PUNJABI, localArtworkKey = "velvet"),
        MusicArtist("singer_amrinder", "Amrinder Gill", "Punjabi Romantic", SingerGroup.PUNJABI, localArtworkKey = "horizon"),
        MusicArtist("singer_honey", "Yo Yo Honey Singh", "Desi Hip-Hop • Party", SingerGroup.HIP_HOP, localArtworkKey = "velvet"),
        MusicArtist("singer_badshah", "Badshah", "Bollywood Rap", SingerGroup.HIP_HOP, localArtworkKey = "solstice"),
        MusicArtist("singer_guru", "Guru Randhawa", "Punjabi Pop", SingerGroup.PUNJABI, localArtworkKey = "aurora"),
        MusicArtist("singer_king", "King", "Indie Pop • Lo-Fi", SingerGroup.LOFI, localArtworkKey = "aurora"),
        MusicArtist("singer_divine", "Divine", "Indian Hip-Hop", SingerGroup.HIP_HOP, localArtworkKey = "velvet"),
        MusicArtist("singer_raftaar", "Raftaar", "Desi Rap", SingerGroup.HIP_HOP, localArtworkKey = "velvet"),
        MusicArtist("singer_krsna", "KR\$NA", "Lyrical Hip-Hop", SingerGroup.HIP_HOP, localArtworkKey = "velvet"),

        // Haryanvi Superstars (New & Old Folk / Ragni)
        MusicArtist("singer_masoom", "Masoom Sharma", "New Haryanvi Hitmaker", SingerGroup.HARYANVI, localArtworkKey = "velvet"),
        MusicArtist("singer_dhanda", "Dhanda Nyoliwala", "New Haryanvi Rap", SingerGroup.HARYANVI, localArtworkKey = "velvet"),
        MusicArtist("singer_khasa", "Khasa Aala Chahar", "New Haryanvi Star", SingerGroup.HARYANVI, localArtworkKey = "solstice"),
        MusicArtist("singer_renuka", "Renuka Panwar", "Haryanvi 52 Gaj Hits", SingerGroup.HARYANVI, localArtworkKey = "aurora"),
        MusicArtist("singer_sapna", "Sapna Choudhary", "Haryanvi Dance Queen", SingerGroup.HARYANVI, localArtworkKey = "solstice"),
        MusicArtist("singer_gulzaar", "Gulzaar Chhaniwala", "Haryanvi Anthem", SingerGroup.HARYANVI, localArtworkKey = "velvet"),
        MusicArtist("singer_sumit", "Sumit Goswami", "Haryanvi Soul • Bass", SingerGroup.HARYANVI, localArtworkKey = "horizon"),
        MusicArtist("singer_raju_punjabi", "Raju Punjabi", "Evergreen Haryanvi Hits", SingerGroup.HARYANVI, localArtworkKey = "aurora"),
        MusicArtist("singer_ajay_hooda", "Ajay Hooda", "Haryanvi Folk • DJ", SingerGroup.HARYANVI, localArtworkKey = "solstice"),
        MusicArtist("singer_gajender", "Gajender Phogat", "Old & Classic Haryanvi", SingerGroup.HARYANVI, localArtworkKey = "horizon"),

        // South Superstars & Superhit BGM Maestros
        MusicArtist("singer_anirudh", "Anirudh Ravichander", "South • Mass BGM", SingerGroup.SOUTH, localArtworkKey = "velvet"),
        MusicArtist("singer_sid_sriram", "Sid Sriram", "South Soul • Lo-Fi", SingerGroup.SOUTH, localArtworkKey = "horizon"),
        MusicArtist("singer_dsp", "Devi Sri Prasad", "Telugu • Pushpa BGM", SingerGroup.SOUTH, localArtworkKey = "solstice"),
        MusicArtist("singer_ravi_basrur", "Ravi Basrur", "KGF • Salaar BGM", SingerGroup.SOUTH, localArtworkKey = "velvet"),
        MusicArtist("singer_thaman", "Thaman S", "Telugu • Mass BGM", SingerGroup.SOUTH, localArtworkKey = "aurora"),
        MusicArtist("singer_yuvan", "Yuvan Shankar Raja", "Tamil • Iconic BGM", SingerGroup.SOUTH, localArtworkKey = "horizon"),
        MusicArtist("singer_keeravaani", "M. M. Keeravaani", "RRR • Baahubali BGM", SingerGroup.SOUTH, localArtworkKey = "solstice"),
        MusicArtist("singer_santhosh", "Santhosh Narayanan", "South Indie • BGM", SingerGroup.SOUTH, localArtworkKey = "aurora"),
        MusicArtist("singer_harris", "Harris Jayaraj", "Tamil Melody • Classic", SingerGroup.SOUTH, localArtworkKey = "horizon"),
        MusicArtist("singer_shreya_south", "Vijay Prakash", "South Playback", SingerGroup.SOUTH, localArtworkKey = "solstice"),

        // Bhojpuri Superstars (New & Old Legends)
        MusicArtist("singer_pawan", "Pawan Singh", "Bhojpuri Power Star", SingerGroup.BHOJPURI, localArtworkKey = "aurora"),
        MusicArtist("singer_khesari", "Khesari Lal Yadav", "New Bhojpuri Hit Machine", SingerGroup.BHOJPURI, localArtworkKey = "solstice"),
        MusicArtist("singer_neelkamal", "Neelkamal Singh", "New Bhojpuri Trending", SingerGroup.BHOJPURI, localArtworkKey = "aurora"),
        MusicArtist("singer_shilpi", "Shilpi Raj", "New Bhojpuri Voice", SingerGroup.BHOJPURI, localArtworkKey = "horizon"),
        MusicArtist("singer_ritesh", "Ritesh Pandey", "New Bhojpuri Beats", SingerGroup.BHOJPURI, localArtworkKey = "velvet"),
        MusicArtist("singer_manoj_tiwari", "Manoj Tiwari", "Old Bhojpuri Legend", SingerGroup.BHOJPURI, localArtworkKey = "solstice"),
        MusicArtist("singer_sharda_sinha", "Sharda Sinha", "Old Bhojpuri Folk Queen", SingerGroup.BHOJPURI, localArtworkKey = "horizon"),
        MusicArtist("singer_nirahua", "Dinesh Lal Yadav Nirahua", "Old & Classic Bhojpuri", SingerGroup.BHOJPURI, localArtworkKey = "aurora"),
        MusicArtist("singer_kalpana", "Kalpana Patowary", "Old Bhojpuri Classic", SingerGroup.BHOJPURI, localArtworkKey = "horizon"),

        // Bhakti, Sufi & Ghazal Legends (Start Era to 2026)
        MusicArtist("singer_nusrat", "Nusrat Fateh Ali Khan", "Sufi • Qawwali Legend", SingerGroup.BHAKTI_SUFI, localArtworkKey = "horizon"),
        MusicArtist("singer_rahat", "Rahat Fateh Ali Khan", "Sufi • Romantic Soul", SingerGroup.BHAKTI_SUFI, localArtworkKey = "solstice"),
        MusicArtist("singer_kailash", "Kailash Kher", "Sufi • Devotional", SingerGroup.BHAKTI_SUFI, localArtworkKey = "aurora"),
        MusicArtist("singer_hansraj", "Hansraj Raghuwanshi", "Shiv Bhakti • 2026", SingerGroup.BHAKTI_SUFI, localArtworkKey = "aurora"),
        MusicArtist("singer_pankaj", "Pankaj Udhas", "Ghazal • Evergreen", SingerGroup.OLD_CLASSICS, localArtworkKey = "horizon"),
        MusicArtist("singer_mehdi", "Mehdi Hassan", "Classic Ghazal Maestro", SingerGroup.OLD_CLASSICS, localArtworkKey = "horizon"),
        MusicArtist("singer_hemant", "Hemant Kumar", "50s–60s Golden Era", SingerGroup.OLD_CLASSICS, localArtworkKey = "solstice"),
        MusicArtist("singer_anup_jalota", "Anup Jalota", "Bhakti • Bhajan Samrat", SingerGroup.BHAKTI_SUFI, localArtworkKey = "aurora"),

        // Regional India Stars (Marathi, Gujarati, Rajasthani, Bengali)
        MusicArtist("singer_ajay_atul", "Ajay-Atul", "Marathi • Bollywood", SingerGroup.REGIONAL, localArtworkKey = "solstice"),
        MusicArtist("singer_aditya_gadhvi", "Aditya Gadhvi", "Gujarati • Khalasi 2026", SingerGroup.REGIONAL, localArtworkKey = "aurora"),
        MusicArtist("singer_falguni", "Falguni Pathak", "Gujarati • Garba Queen", SingerGroup.REGIONAL, localArtworkKey = "solstice"),
        MusicArtist("singer_mame_khan", "Mame Khan", "Rajasthani Folk • Sufi", SingerGroup.REGIONAL, localArtworkKey = "velvet"),

        // Global & Phonk / Lo-Fi Icons (1980s Legends to 2026)
        MusicArtist("singer_weeknd", "The Weeknd", "Global Pop • 2026", SingerGroup.GLOBAL, localArtworkKey = "velvet"),
        MusicArtist("singer_taylor", "Taylor Swift", "Global Pop • 2026", SingerGroup.GLOBAL, localArtworkKey = "aurora"),
        MusicArtist("singer_michael_jackson", "Michael Jackson", "80s–90s Pop Legend", SingerGroup.GLOBAL, localArtworkKey = "solstice"),
        MusicArtist("singer_coldplay", "Coldplay", "Global Rock • Anthems", SingerGroup.GLOBAL, localArtworkKey = "aurora"),
        MusicArtist("singer_bruno_mars", "Bruno Mars", "Global Pop • Soul 2026", SingerGroup.GLOBAL, localArtworkKey = "solstice"),
        MusicArtist("singer_dua_lipa", "Dua Lipa", "Global Dance Pop", SingerGroup.GLOBAL, localArtworkKey = "velvet"),
        MusicArtist("singer_eminem", "Eminem", "Hip-Hop Legend", SingerGroup.HIP_HOP, localArtworkKey = "velvet"),
        MusicArtist("singer_drake", "Drake", "Global Hip-Hop", SingerGroup.GLOBAL, localArtworkKey = "horizon"),
        MusicArtist("singer_alan", "Alan Walker", "EDM • Chill", SingerGroup.GLOBAL, localArtworkKey = "aurora"),
        MusicArtist("singer_billie", "Billie Eilish", "Alt Pop • Lo-Fi 2026", SingerGroup.LOFI, localArtworkKey = "horizon"),
        MusicArtist("singer_ed", "Ed Sheeran", "Acoustic Pop", SingerGroup.GLOBAL, localArtworkKey = "solstice"),
        MusicArtist("singer_kordhell", "Kordhell", "Phonk Drift", SingerGroup.GLOBAL, localArtworkKey = "velvet")
    )

    fun filterFeatured(group: SingerGroup): List<MusicArtist> {
        if (group == SingerGroup.ALL) return featuredSingers
        if (group == SingerGroup.OLD_CLASSICS) {
            return featuredSingers.filter {
                it.group == SingerGroup.OLD_CLASSICS ||
                    it.category.contains("Old", ignoreCase = true) ||
                    it.name in setOf("Gurdas Maan", "Babbu Maan", "Amar Singh Chamkila", "Manoj Tiwari", "Sharda Sinha", "Gajender Phogat")
            }
        }
        if (group == SingerGroup.LOFI) {
            // Every singer has Lo-Fi mode, highlight top melodic/lo-fi icons first
            val lofiFirst = featuredSingers.filter {
                it.group == SingerGroup.LOFI ||
                    it.name in setOf("Arijit Singh", "Atif Aslam", "Shreya Ghoshal", "AP Dhillon", "KK", "Pawan Singh", "The Weeknd", "Kishore Kumar", "Mohammed Rafi")
            }
            return lofiFirst
        }
        return featuredSingers.filter { it.group == group }
    }

    /**
     * Searches official Deezer Public REST API for ANY singer in the world (with real portrait photos).
     */
    fun searchDeezerArtists(query: String, limit: Int = 12): List<MusicArtist> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        val body = httpGet("https://api.deezer.com/search/artist?q=$encoded&limit=$limit") ?: return emptyList()
        return runCatching {
            val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
            val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
            val list = ArrayList<MusicArtist>(data.length())
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                val name = obj.optString("name", "").trim()
                if (id <= 0L || name.isEmpty()) continue
                val pic = obj.optString("picture_big", "")
                    .ifBlank { obj.optString("picture_medium", "") }
                    .replace("http://", "https://")
                val fans = obj.optLong("nb_fan", 0L)
                val fansText = when {
                    fans >= 1_000_000L -> String.format("%.1fM fans", fans / 1_000_000.0)
                    fans >= 1_000L -> "${fans / 1_000L}K fans"
                    fans > 0L -> "$fans fans"
                    else -> "Artist"
                }
                list.add(
                    MusicArtist(
                        id = "deezer_artist_$id",
                        name = name,
                        category = "Singer • Artist",
                        group = SingerGroup.ALL,
                        imageUrl = pic,
                        localArtworkKey = artKeys[i % artKeys.size],
                        followersLabel = fansText,
                        deezerArtistId = id
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches official top songs for a singer via Deezer Public API (supports any singer worldwide).
     */
    fun fetchDeezerArtistTopTracks(artist: MusicArtist, limit: Int = 25): Pair<MusicArtist, List<TrackEntity>> {
        var resolvedArtist = artist
        var dzId = artist.deezerArtistId
        if (dzId == null) {
            val matched = searchDeezerArtists(artist.name, limit = 3)
                .firstOrNull { it.name.equals(artist.name, ignoreCase = true) }
                ?: searchDeezerArtists(artist.name, limit = 1).firstOrNull()
            if (matched != null) {
                dzId = matched.deezerArtistId
                resolvedArtist = artist.copy(
                    imageUrl = artist.imageUrl.ifBlank { matched.imageUrl },
                    followersLabel = artist.followersLabel.ifBlank { matched.followersLabel },
                    deezerArtistId = dzId
                )
            }
        }
        val tracks = if (dzId != null) {
            val body = httpGet("https://api.deezer.com/artist/$dzId/top?limit=$limit")
            parseDeezerTracksJson(body, genreLabel = artist.category.substringBefore("•").trim().ifBlank { "Singer" }, fallbackArtKey = artist.localArtworkKey)
        } else emptyList()

        return resolvedArtist to tracks
    }

    /**
     * Searches official Deezer Public REST API for tracks (used for universal mainstream & singer search).
     */
    fun searchDeezerTracks(query: String, genreLabel: String = "Music", fallbackArtKey: String = "solstice", limit: Int = 20): List<TrackEntity> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val body = httpGet("https://api.deezer.com/search/track?q=$encoded&limit=$limit")
        return parseDeezerTracksJson(body, genreLabel, fallbackArtKey)
    }

    /**
     * Searches official Deezer Public REST API for albums by singer or query.
     */
    fun searchDeezerAlbums(query: String, fallbackArtKey: String = "solstice", limit: Int = 8): List<MusicAlbum> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val body = httpGet("https://api.deezer.com/search/album?q=$encoded&limit=$limit") ?: return emptyList()
        return runCatching {
            val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
            val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
            val result = ArrayList<MusicAlbum>(data.length())
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                val title = obj.optString("title", "").trim()
                if (id <= 0L || title.isEmpty()) continue
                val artistName = obj.optJSONObject("artist")?.optString("name", "")?.trim().orEmpty().ifBlank { "Various Artists" }
                val cover = obj.optString("cover_big", "")
                    .ifBlank { obj.optString("cover_medium", "") }
                    .replace("http://", "https://")
                val nbTracks = obj.optInt("nb_tracks", 0).coerceAtLeast(1)
                result.add(
                    MusicAlbum(
                        id = "deezer_album_$id",
                        title = title,
                        artist = artistName,
                        genre = "Album",
                        artworkUrl = cover,
                        localArtworkKey = artKeys[i % artKeys.size],
                        expectedTrackCount = nbTracks,
                        totalDurationMs = nbTracks * 215_000L
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    fun fetchDeezerAlbumTracks(deezerAlbumId: String, albumTitle: String, artworkUrl: String, fallbackArtKey: String): List<TrackEntity> {
        val body = httpGet("https://api.deezer.com/album/$deezerAlbumId/tracks?limit=30")
        return parseDeezerTracksJson(
            body = body,
            genreLabel = "Album",
            fallbackArtKey = fallbackArtKey,
            forcedAlbum = albumTitle,
            forcedArtwork = artworkUrl
        )
    }

    /**
     * Searches Apple iTunes Search API (India storefront) for mainstream Bollywood/Hindi/Punjabi/Bhojpuri/Global songs.
     */
    fun searchItunesTracks(query: String, genreLabel: String = "Music", fallbackArtKey: String = "aurora", limit: Int = 15): List<TrackEntity> {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val body = httpGet("https://itunes.apple.com/search?term=$encoded&media=music&entity=song&country=IN&limit=$limit")
            ?: return emptyList()
        return runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: JSONArray()
            val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
            val baseIdx = artKeys.indexOf(fallbackArtKey).coerceAtLeast(0)
            val now = System.currentTimeMillis()
            val tracks = ArrayList<TrackEntity>(results.length())
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val id = obj.optLong("trackId", 0L)
                val title = obj.optString("trackName", "").trim()
                val preview = obj.optString("previewUrl", "").trim()
                if (id <= 0L || title.isEmpty() || !preview.startsWith("https://")) continue
                val artist = obj.optString("artistName", "").trim().ifBlank { "Artist" }
                val album = obj.optString("collectionName", "").trim().ifBlank { title }
                val rawArt = obj.optString("artworkUrl100", "")
                val artUrl = rawArt.replace("100x100bb", "500x500bb").replace("http://", "https://")
                val durMs = obj.optLong("trackTimeMillis", 210_000L).coerceAtLeast(30_000L)
                val genre = obj.optString("primaryGenreName", "").trim().ifBlank { genreLabel }
                tracks.add(
                    TrackEntity(
                        id = "itunes_$id",
                        title = title,
                        artist = artist,
                        album = album,
                        genre = genre,
                        durationMs = durMs,
                        streamUrl = preview,
                        artworkUrl = artUrl,
                        localArtworkKey = artKeys[(baseIdx + i) % artKeys.size],
                        sourceType = TrackSourceType.CATALOG_STREAM,
                        addedAt = now - i
                    )
                )
            }
            tracks
        }.getOrDefault(emptyList())
    }

    private fun parseDeezerTracksJson(
        body: String?,
        genreLabel: String,
        fallbackArtKey: String,
        forcedAlbum: String? = null,
        forcedArtwork: String? = null
    ): List<TrackEntity> {
        if (body.isNullOrBlank()) return emptyList()
        return runCatching {
            val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
            val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
            val baseIdx = artKeys.indexOf(fallbackArtKey).coerceAtLeast(0)
            val now = System.currentTimeMillis()
            val list = ArrayList<TrackEntity>(data.length())
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val id = obj.optLong("id", 0L)
                val title = obj.optString("title", "").trim()
                val preview = obj.optString("preview", "").trim().replace("http://", "https://")
                if (id <= 0L || title.isEmpty() || !preview.startsWith("https://")) continue
                val artist = obj.optJSONObject("artist")?.optString("name", "")?.trim().orEmpty().ifBlank { "Artist" }
                val albumObj = obj.optJSONObject("album")
                val albumTitle = forcedAlbum?.takeIf { it.isNotBlank() }
                    ?: albumObj?.optString("title", "")?.trim().orEmpty().ifBlank { title }
                val artUrl = forcedArtwork?.takeIf { it.isNotBlank() }
                    ?: albumObj?.optString("cover_big", "")
                        ?.ifBlank { albumObj.optString("cover_medium", "") }
                        ?.replace("http://", "https://")
                        .orEmpty()
                val durSec = obj.optLong("duration", 210L).coerceAtLeast(30L)
                list.add(
                    TrackEntity(
                        id = "dz_$id",
                        title = title,
                        artist = artist,
                        album = albumTitle,
                        genre = genreLabel,
                        durationMs = durSec * 1000L,
                        streamUrl = preview,
                        artworkUrl = artUrl,
                        localArtworkKey = artKeys[(baseIdx + i) % artKeys.size],
                        sourceType = TrackSourceType.CATALOG_STREAM,
                        addedAt = now - i
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    private fun httpGet(endpoint: String): String? {
        if (!endpoint.startsWith("https://")) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "AuraPlay/1.0 Android")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
