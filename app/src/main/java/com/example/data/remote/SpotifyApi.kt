package com.example.data.remote

import com.example.data.local.TrackEntity
import com.example.data.local.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Real Spotify Web API v1 client authenticated via OAuth 2.0 PKCE.
 * Fetches Spotify catalog tracks, artists, albums, user's Liked Songs, and Playlists.
 * Note: Spotify DRM-locks full audio streams on external apps, so tracks without a
 * Spotify preview_url are transparently matched against open full-length streams when played
 * and also retain their real `spotify_<id>` identifier for 1-tap "Open in Spotify".
 */
class SpotifyApi(private val authManager: SpotifyAuthManager) {

    companion object {
        private const val API_BASE = "https://api.spotify.com/v1"

        fun extractSpotifyTrackId(trackId: String): String? =
            if (trackId.startsWith("spotify_")) trackId.removePrefix("spotify_").takeIf { it.isNotBlank() } else null

        fun spotifyTrackWebUrl(spotifyId: String): String =
            "https://open.spotify.com/track/$spotifyId"
    }

    suspend fun searchTracks(query: String, limit: Int = 20): List<TrackEntity> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken() ?: return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val body = authorizedGet("$API_BASE/search?q=$encoded&type=track&market=IN&limit=${limit.coerceIn(1, 30)}", token)
            ?: return@withContext emptyList()
        runCatching {
            val items = JSONObject(body).optJSONObject("tracks")?.optJSONArray("items") ?: JSONArray()
            parseSpotifyTracks(items, genreLabel = "Spotify")
        }.getOrDefault(emptyList())
    }

    suspend fun searchArtists(query: String, limit: Int = 12): List<MusicArtist> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken() ?: return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val body = authorizedGet("$API_BASE/search?q=$encoded&type=artist&market=IN&limit=${limit.coerceIn(1, 20)}", token)
            ?: return@withContext emptyList()
        runCatching {
            val items = JSONObject(body).optJSONObject("artists")?.optJSONArray("items") ?: JSONArray()
            val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
            val result = ArrayList<MusicArtist>(items.length())
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", "").trim()
                if (id.isEmpty() || name.isEmpty()) continue
                val imgUrl = pickBestImage(obj.optJSONArray("images"))
                val genres = obj.optJSONArray("genres")
                val topGenre = genres?.optString(0)?.takeIf { it.isNotBlank() }
                    ?.replaceFirstChar { it.uppercase() } ?: "Spotify Artist"
                val followers = obj.optJSONObject("followers")?.optLong("total", 0L) ?: 0L
                result.add(
                    MusicArtist(
                        id = "spotify_artist_$id",
                        name = name,
                        category = topGenre,
                        group = SingerGroup.ALL,
                        imageUrl = imgUrl,
                        localArtworkKey = artKeys[i % artKeys.size],
                        followersLabel = formatFollowersCount(followers),
                        spotifyArtistId = id
                    )
                )
            }
            result
        }.getOrDefault(emptyList())
    }

    suspend fun searchAlbums(query: String, limit: Int = 8): List<MusicAlbum> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken() ?: return@withContext emptyList()
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val body = authorizedGet("$API_BASE/search?q=$encoded&type=album&market=IN&limit=${limit.coerceIn(1, 15)}", token)
            ?: return@withContext emptyList()
        runCatching {
            val items = JSONObject(body).optJSONObject("albums")?.optJSONArray("items") ?: JSONArray()
            parseSpotifyAlbums(items)
        }.getOrDefault(emptyList())
    }

    suspend fun fetchArtistTopTracks(artistName: String, spotifyArtistId: String?, lofiOnly: Boolean): List<TrackEntity> =
        withContext(Dispatchers.IO) {
            val token = authManager.getValidAccessToken() ?: return@withContext emptyList()
            if (lofiOnly) {
                return@withContext searchTracks("$artistName lofi slowed reverb", limit = 20)
            }
            val resolvedId = spotifyArtistId?.takeIf { it.isNotBlank() }
                ?: searchArtists(artistName, limit = 1).firstOrNull()?.spotifyArtistId
                ?: return@withContext searchTracks("artist:$artistName", limit = 20)

            val body = authorizedGet("$API_BASE/artists/$resolvedId/top-tracks?market=IN", token)
                ?: return@withContext searchTracks(artistName, limit = 20)
            runCatching {
                val arr = JSONObject(body).optJSONArray("tracks") ?: JSONArray()
                parseSpotifyTracks(arr, genreLabel = "Spotify")
            }.getOrDefault(emptyList())
        }

    suspend fun fetchAlbumTracks(spotifyAlbumId: String, albumTitle: String, artworkUrl: String): List<TrackEntity> =
        withContext(Dispatchers.IO) {
            val token = authManager.getValidAccessToken() ?: return@withContext emptyList()
            val body = authorizedGet("$API_BASE/albums/$spotifyAlbumId/tracks?market=IN&limit=30", token)
                ?: return@withContext emptyList()
            runCatching {
                val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
                parseSpotifyTracks(items, genreLabel = "Spotify", fallbackAlbum = albumTitle, fallbackArtwork = artworkUrl)
            }.getOrDefault(emptyList())
        }

    suspend fun fetchUserSavedTracks(limit: Int = 30): Result<List<TrackEntity>> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken()
            ?: return@withContext Result.failure(IllegalStateException("Connect Spotify to load your Liked Songs"))
        val body = authorizedGet("$API_BASE/me/tracks?market=IN&limit=${limit.coerceIn(1, 50)}", token)
            ?: return@withContext Result.failure(IllegalStateException("Could not fetch Spotify Liked Songs"))
        runCatching {
            val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
            val trackObjects = JSONArray()
            for (i in 0 until items.length()) {
                items.optJSONObject(i)?.optJSONObject("track")?.let { trackObjects.put(it) }
            }
            parseSpotifyTracks(trackObjects, genreLabel = "Spotify Liked")
        }
    }

    suspend fun fetchUserPlaylists(limit: Int = 15): Result<List<MusicAlbum>> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken()
            ?: return@withContext Result.failure(IllegalStateException("Connect Spotify to view your Spotify Playlists"))
        val body = authorizedGet("$API_BASE/me/playlists?limit=${limit.coerceIn(1, 30)}", token)
            ?: return@withContext Result.failure(IllegalStateException("Could not load Spotify playlists"))
        runCatching {
            val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
            val artKeys = listOf("aurora", "solstice", "velvet", "horizon")
            val albums = ArrayList<MusicAlbum>(items.length())
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val name = obj.optString("name", "").trim()
                if (id.isEmpty() || name.isEmpty()) continue
                val owner = obj.optJSONObject("owner")?.optString("display_name", "Spotify") ?: "Spotify"
                val artUrl = pickBestImage(obj.optJSONArray("images"))
                val totalTracks = obj.optJSONObject("tracks")?.optInt("total", 0) ?: 0
                albums.add(
                    MusicAlbum(
                        id = "spotify_playlist_$id",
                        title = name,
                        artist = owner,
                        genre = "Spotify",
                        artworkUrl = artUrl,
                        localArtworkKey = artKeys[i % artKeys.size],
                        expectedTrackCount = totalTracks,
                        totalDurationMs = totalTracks * 210_000L
                    )
                )
            }
            albums
        }
    }

    suspend fun fetchPlaylistTracks(spotifyPlaylistId: String, playlistTitle: String): List<TrackEntity> =
        withContext(Dispatchers.IO) {
            val token = authManager.getValidAccessToken() ?: return@withContext emptyList()
            val body = authorizedGet("$API_BASE/playlists/$spotifyPlaylistId/tracks?market=IN&limit=35", token)
                ?: return@withContext emptyList()
            runCatching {
                val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
                val trackObjects = JSONArray()
                for (i in 0 until items.length()) {
                    items.optJSONObject(i)?.optJSONObject("track")?.let { trackObjects.put(it) }
                }
                parseSpotifyTracks(trackObjects, genreLabel = "Spotify", fallbackAlbum = playlistTitle)
            }.getOrDefault(emptyList())
        }

    private fun parseSpotifyAlbums(items: JSONArray): List<MusicAlbum> {
        val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
        val list = ArrayList<MusicAlbum>(items.length())
        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            val title = obj.optString("name", "").trim()
            if (id.isEmpty() || title.isEmpty()) continue
            val artistsArr = obj.optJSONArray("artists")
            val artistName = buildArtistsString(artistsArr).ifBlank { "Spotify Artist" }
            val artUrl = pickBestImage(obj.optJSONArray("images"))
            val totalTracks = obj.optInt("total_tracks", 0).coerceAtLeast(1)
            list.add(
                MusicAlbum(
                    id = "spotify_album_$id",
                    title = title,
                    artist = artistName,
                    genre = "Spotify",
                    artworkUrl = artUrl,
                    localArtworkKey = artKeys[i % artKeys.size],
                    expectedTrackCount = totalTracks,
                    totalDurationMs = totalTracks * 210_000L
                )
            )
        }
        return list
    }

    private fun parseSpotifyTracks(
        items: JSONArray,
        genreLabel: String,
        fallbackAlbum: String = "Spotify",
        fallbackArtwork: String = ""
    ): List<TrackEntity> {
        val artKeys = listOf("solstice", "aurora", "velvet", "horizon")
        val now = System.currentTimeMillis()
        val result = ArrayList<TrackEntity>(items.length())

        for (i in 0 until items.length()) {
            val obj = items.optJSONObject(i) ?: continue
            val id = obj.optString("id", "").trim()
            val title = obj.optString("name", "").trim()
            if (id.isEmpty() || title.isEmpty()) continue

            val artist = buildArtistsString(obj.optJSONArray("artists")).ifBlank { "Spotify Artist" }
            val albumObj = obj.optJSONObject("album")
            val albumTitle = albumObj?.optString("name", "")?.trim()?.ifBlank { fallbackAlbum } ?: fallbackAlbum
            val artUrl = pickBestImage(albumObj?.optJSONArray("images")).ifBlank { fallbackArtwork }
            val durationMs = obj.optLong("duration_ms", 210_000L).coerceAtLeast(30_000L)
            val previewUrl = obj.optString("preview_url", "").trim().takeIf { it.startsWith("https://") }.orEmpty()

            result.add(
                TrackEntity(
                    id = "spotify_$id",
                    title = title,
                    artist = artist,
                    album = albumTitle,
                    genre = genreLabel,
                    durationMs = durationMs,
                    streamUrl = previewUrl,
                    artworkUrl = artUrl,
                    localArtworkKey = artKeys[i % artKeys.size],
                    sourceType = TrackSourceType.SPOTIFY_CATALOG,
                    addedAt = now - i
                )
            )
        }
        return result
    }

    private fun buildArtistsString(arr: JSONArray?): String {
        if (arr == null || arr.length() == 0) return ""
        val names = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val n = arr.optJSONObject(i)?.optString("name", "")?.trim().orEmpty()
            if (n.isNotEmpty()) names.add(n)
        }
        return names.joinToString(", ")
    }

    private fun pickBestImage(images: JSONArray?): String {
        if (images == null || images.length() == 0) return ""
        val preferred = images.optJSONObject(1)?.optString("url", "")?.trim()
            ?.takeIf { it.startsWith("https://") }
        return preferred
            ?: images.optJSONObject(0)?.optString("url", "")?.trim()?.takeIf { it.startsWith("https://") }.orEmpty()
    }

    private fun formatFollowersCount(count: Long): String = when {
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM fans", count / 1_000_000.0)
        count >= 1_000L -> "${count / 1_000L}K fans"
        count > 0L -> "$count fans"
        else -> "Spotify Artist"
    }

    private fun authorizedGet(endpoint: String, accessToken: String): String? {
        if (!endpoint.startsWith("https://api.spotify.com/")) return null
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9_000
                readTimeout = 12_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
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
