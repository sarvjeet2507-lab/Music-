package com.example.data.remote

import android.annotation.SuppressLint
import android.util.Base64
import com.example.data.local.TrackEntity
import com.example.data.local.TrackSourceType
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Full-length Spotify Alternative catalog client backed by JioSaavn's public web API
 * (zero API key required) with full 3–7 minute 160/320kbps AAC streams (and adaptive 96kbps
 * fallback for 1-bar weak cellular signals) and exact durations.
 */
object SaavnCatalogApi {

    private const val WEB_API_BASE = "https://www.jiosaavn.com/api.php"
    private const val DES_KEY = "38346591"
    private const val RESPONSE_CACHE_TTL_MS = 6 * 60_000L
    private const val MAX_CACHE_ENTRIES = 48

    @Volatile
    var preferLowBandwidth: Boolean = false

    private val responseCache = ConcurrentHashMap<String, Pair<Long, String>>()

    fun toLowBandwidthStreamUrl(url: String): String {
        return when {
            url.contains("_320.mp4") -> url.replace("_320.mp4", "_96.mp4")
            url.contains("_160.mp4") -> url.replace("_160.mp4", "_96.mp4")
            else -> url
        }
    }

    data class SaavnTrackWithMeta(
        val track: TrackEntity,
        val year: Int = 0,
        val playCount: Long = 0L,
        val releaseDate: String = ""
    )

    fun searchSongs(
        query: String,
        genreLabel: String = "Music",
        fallbackArtKey: String = "solstice",
        limit: Int = 35,
        page: Int = 1
    ): List<TrackEntity> = searchSongsWithMeta(
        query = query,
        genreLabel = genreLabel,
        fallbackArtKey = fallbackArtKey,
        limit = limit,
        page = page
    ).map { it.track }

    fun searchSongsWithMeta(
        query: String,
        genreLabel: String = "Music",
        fallbackArtKey: String = "solstice",
        limit: Int = 35,
        page: Int = 1
    ): List<SaavnTrackWithMeta> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val safePage = page.coerceAtLeast(1)
        val endpoint =
            "$WEB_API_BASE?__call=search.getResults&p=$safePage&q=$encoded&_format=json&_marker=0&ctx=web6dot0&n=${limit.coerceIn(1, 40)}"
        val body = httpGet(endpoint) ?: return emptyList()
        return runCatching {
            val root = JSONObject(body)
            val results = root.optJSONArray("results") ?: return@runCatching emptyList()
            parseSongArrayWithMeta(results, genreLabel, fallbackArtKey)
        }.getOrDefault(emptyList())
    }

    fun searchAlbums(
        query: String,
        genreLabel: String = "Album",
        fallbackArtKey: String = "aurora",
        limit: Int = 12,
        page: Int = 1
    ): List<MusicAlbum> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val safePage = page.coerceAtLeast(1)
        val endpoint =
            "$WEB_API_BASE?__call=search.getAlbumResults&p=$safePage&q=$encoded&_format=json&_marker=0&ctx=web6dot0&n=${limit.coerceIn(1, 20)}"
        val body = httpGet(endpoint) ?: return emptyList()
        return runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
            val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
            val baseIdx = artKeys.indexOf(fallbackArtKey).coerceAtLeast(0)
            val albums = ArrayList<MusicAlbum>(results.length())
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val title = decodeHtml(obj.optString("title", "").ifBlank { obj.optString("name", "") })
                if (id.isEmpty() || title.isEmpty()) continue

                val moreInfo = obj.optJSONObject("more_info")
                val artist = decodeHtml(
                    extractArtistsFromMoreInfo(moreInfo)
                        .ifBlank { obj.optString("subtitle", "") }
                        .ifBlank { obj.optString("music", "") }
                        .ifBlank { "Various Artists" }
                )
                val artUrl = upgradeArtworkUrl(obj.optString("image", ""))
                val songCount = moreInfo?.optString("song_count", "")?.toIntOrNull()
                    ?: obj.optInt("song_count", 0)
                val effectiveCount = songCount.coerceAtLeast(1)

                albums.add(
                    MusicAlbum(
                        id = "saavn_album_$id",
                        title = title,
                        artist = artist,
                        genre = genreLabel,
                        artworkUrl = artUrl,
                        localArtworkKey = artKeys[(baseIdx + i) % artKeys.size],
                        expectedTrackCount = effectiveCount,
                        totalDurationMs = effectiveCount * 240_000L
                    )
                )
            }
            albums
        }.getOrDefault(emptyList())
    }

    fun fetchAlbumTracks(
        saavnAlbumId: String,
        albumTitle: String,
        fallbackArtKey: String = "solstice"
    ): List<TrackEntity> {
        val cleanId = saavnAlbumId.trim()
        if (cleanId.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(cleanId, "UTF-8")
        val endpoint =
            "$WEB_API_BASE?__call=content.getAlbumDetails&_format=json&cc=in&_marker=0&ctx=web6dot0&albumid=$encoded"
        val body = httpGet(endpoint) ?: return emptyList()
        return runCatching {
            val root = JSONObject(body)
            val list = root.optJSONArray("list")
                ?: root.optJSONArray("songs")
                ?: return@runCatching emptyList()
            parseSongArray(
                results = list,
                genreLabel = "Album",
                fallbackArtKey = fallbackArtKey,
                forcedAlbum = albumTitle
            )
        }.getOrDefault(emptyList())
    }

    fun searchArtists(query: String, limit: Int = 10): List<MusicArtist> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
        val endpoint =
            "$WEB_API_BASE?__call=search.getArtistResults&p=1&q=$encoded&_format=json&_marker=0&ctx=web6dot0&n=${limit.coerceIn(1, 15)}"
        val body = httpGet(endpoint) ?: return emptyList()
        return runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
            val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
            val artists = ArrayList<MusicArtist>(results.length())
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val name = decodeHtml(obj.optString("name", "").ifBlank { obj.optString("title", "") })
                if (id.isEmpty() || name.isEmpty()) continue
                val img = upgradeArtworkUrl(obj.optString("image", ""))
                val role = decodeHtml(obj.optString("role", "Singer").ifBlank { "Singer" })
                artists.add(
                    MusicArtist(
                        id = "saavn_artist_$id",
                        name = name,
                        category = "$role • Full Songs",
                        group = SingerGroup.ALL,
                        imageUrl = img,
                        localArtworkKey = artKeys[i % artKeys.size]
                    )
                )
            }
            artists
        }.getOrDefault(emptyList())
    }

    private fun parseSongArray(
        results: JSONArray,
        genreLabel: String,
        fallbackArtKey: String,
        forcedAlbum: String? = null
    ): List<TrackEntity> = parseSongArrayWithMeta(
        results = results,
        genreLabel = genreLabel,
        fallbackArtKey = fallbackArtKey,
        forcedAlbum = forcedAlbum
    ).map { it.track }

    private fun parseSongArrayWithMeta(
        results: JSONArray,
        genreLabel: String,
        fallbackArtKey: String,
        forcedAlbum: String? = null
    ): List<SaavnTrackWithMeta> {
        val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
        val baseIdx = artKeys.indexOf(fallbackArtKey).coerceAtLeast(0)
        val now = System.currentTimeMillis()
        val tracks = ArrayList<SaavnTrackWithMeta>(results.length())

        for (i in 0 until results.length()) {
            val obj = results.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            val title = decodeHtml(obj.optString("title", "").ifBlank { obj.optString("song", "") })
            if (id.isEmpty() || title.isEmpty()) continue

            val moreInfo = obj.optJSONObject("more_info")
            val encryptedUrl = moreInfo?.optString("encrypted_media_url", "")?.trim().orEmpty()
                .ifBlank { obj.optString("encrypted_media_url", "").trim() }
            val has320 = moreInfo?.optString("320kbps", "")?.equals("true", ignoreCase = true) == true ||
                obj.optString("320kbps", "").equals("true", ignoreCase = true)

            val streamUrl = decryptMediaUrl(encryptedUrl, prefer320 = has320)
                ?: moreInfo?.optString("vlink", "")?.trim()?.takeIf { it.startsWith("https://") }
                ?: continue

            val durationSec = moreInfo?.optString("duration", "")?.trim()?.toLongOrNull()
                ?: obj.optString("duration", "").trim().toLongOrNull()
                ?: 220L
            // Filter out tiny clips; allow real full songs (>= 60s)
            if (durationSec in 1L..59L) continue

            val artist = decodeHtml(
                extractArtistsFromMoreInfo(moreInfo)
                    .ifBlank { obj.optString("primary_artists", "") }
                    .ifBlank { obj.optString("subtitle", "").substringBefore(" - ") }
                    .ifBlank { "Artist" }
            )
            val album = decodeHtml(
                forcedAlbum?.takeIf { it.isNotBlank() }
                    ?: moreInfo?.optString("album", "").orEmpty()
                        .ifBlank { obj.optString("album", "") }
                        .ifBlank { title }
            )
            val language = obj.optString("language", "").trim()
                .replaceFirstChar { it.uppercase() }
            val genericFeedLabels = setOf(
                "", "all songs", "2026 all songs", "2000s all songs", "50s–90s all songs",
                "new & trending", "trending", "music",
                "search", "singer hits", "full song", "album"
            )
            val resolvedGenre = if (genreLabel.trim().lowercase() in genericFeedLabels && language.isNotBlank()) {
                language
            } else {
                genreLabel.ifBlank { language.ifBlank { "Music" } }
            }
            val artUrl = upgradeArtworkUrl(obj.optString("image", ""))
            val releaseDate = (moreInfo?.optString("release_date", "")?.trim().orEmpty()
                .ifBlank { obj.optString("release_date", "").trim() })
            val year = obj.optString("year", "").trim().take(4).toIntOrNull()
                ?: releaseDate.take(4).toIntOrNull()
                ?: 0
            val playCount = obj.optString("play_count", "").trim().replace(",", "").toLongOrNull()
                ?: moreInfo?.optString("play_count", "")?.trim()?.replace(",", "")?.toLongOrNull()
                ?: obj.optLong("play_count", 0L)

            val candidate = TrackEntity(
                id = "saavn_$id",
                title = title,
                artist = artist,
                album = album,
                genre = resolvedGenre,
                durationMs = durationSec.coerceAtLeast(60L) * 1000L,
                streamUrl = streamUrl,
                artworkUrl = artUrl,
                localArtworkKey = artKeys[(baseIdx + i) % artKeys.size],
                sourceType = TrackSourceType.CATALOG_STREAM,
                addedAt = now - i
            )
            if (!TrackCategoryMatcher.isBhaktiTrack(candidate)) {
                tracks.add(
                    SaavnTrackWithMeta(
                        track = candidate,
                        year = year,
                        playCount = playCount,
                        releaseDate = releaseDate
                    )
                )
            }
        }
        return tracks
    }

    private fun extractArtistsFromMoreInfo(moreInfo: JSONObject?): String {
        if (moreInfo == null) return ""
        val artistMap = moreInfo.optJSONObject("artistMap")
        val primary = artistMap?.optJSONArray("primary_artists")
            ?: artistMap?.optJSONArray("singers")
            ?: artistMap?.optJSONArray("artists")
        if (primary != null && primary.length() > 0) {
            val names = LinkedHashSet<String>()
            for (i in 0 until primary.length().coerceAtMost(3)) {
                val n = primary.optJSONObject(i)?.optString("name", "")?.trim().orEmpty()
                if (n.isNotEmpty()) names.add(n)
            }
            if (names.isNotEmpty()) return names.joinToString(", ")
        }
        return moreInfo.optString("music", "").trim()
    }

    /**
     * Decodes JioSaavn's standard DES-ECB media URL into a direct HTTPS full-length AAC stream.
     */
    @SuppressLint("GetInstance")
    private fun decryptMediaUrl(encrypted: String, prefer320: Boolean): String? {
        if (encrypted.isBlank()) return null
        if (encrypted.startsWith("https://")) return encrypted
        return runCatching {
            val decodedBytes = Base64.decode(encrypted, Base64.DEFAULT)
            val keySpec = SecretKeySpec(DES_KEY.toByteArray(Charsets.UTF_8), "DES")
            val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec)
            val decrypted = String(cipher.doFinal(decodedBytes), Charsets.UTF_8).trim()
            val httpsUrl = decrypted.replace("http://", "https://")
            if (!httpsUrl.startsWith("https://")) return@runCatching null
            val upgraded = when {
                preferLowBandwidth -> toLowBandwidthStreamUrl(httpsUrl)
                prefer320 && httpsUrl.contains("_96.mp4") -> httpsUrl.replace("_96.mp4", "_320.mp4")
                httpsUrl.contains("_96.mp4") -> httpsUrl.replace("_96.mp4", "_160.mp4")
                else -> httpsUrl
            }
            upgraded
        }.getOrNull()
    }

    private fun upgradeArtworkUrl(raw: String): String {
        val cleaned = raw.trim().replace("http://", "https://")
        if (!cleaned.startsWith("https://")) return ""
        return cleaned
            .replace("150x150", "500x500")
            .replace("50x50", "500x500")
    }

    private fun decodeHtml(input: String): String {
        if (input.isBlank()) return ""
        return input
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }

    private fun httpGet(endpoint: String): String? {
        if (!endpoint.startsWith("https://www.jiosaavn.com/")) return null
        val now = System.currentTimeMillis()
        val cached = responseCache[endpoint]
        if (cached != null && (now - cached.first) < RESPONSE_CACHE_TTL_MS) {
            return cached.second
        }

        val attempts = 2
        for (attempt in 0 until attempts) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = if (attempt == 0) 12_000 else 18_000
                    readTimeout = if (attempt == 0) 16_000 else 24_000
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                    setRequestProperty(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                    )
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    if (responseCache.size >= MAX_CACHE_ENTRIES) {
                        val oldestKey = responseCache.entries.minByOrNull { it.value.first }?.key
                        if (oldestKey != null) responseCache.remove(oldestKey)
                    }
                    responseCache[endpoint] = System.currentTimeMillis() to body
                    return body
                }
            } catch (_: Exception) {
                // Retry once on transient 1-bar cellular timeout or IO glitch
            } finally {
                conn?.disconnect()
            }
            if (attempt == 0) {
                try {
                    Thread.sleep(220L)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }
        return cached?.second
    }
}
