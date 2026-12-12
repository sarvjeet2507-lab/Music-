package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.spotifyAuthStore by preferencesDataStore(name = "auraplay_spotify_auth")

data class SpotifySessionState(
    val isConfigured: Boolean = false,
    val isConnected: Boolean = false,
    val displayName: String = "",
    val hasValidToken: Boolean = false
)

/**
 * Real Spotify OAuth 2.0 PKCE authentication manager.
 * Uses only the public SPOTIFY_CLIENT_ID from BuildConfig (Secrets panel) with
 * SHA-256 PKCE code challenge and cryptographic state verification — no client secret in APK.
 */
class SpotifyAuthManager(private val context: Context) {

    companion object {
        const val REDIRECT_URI = "auraplay://spotify-callback"
        private const val AUTH_ENDPOINT = "https://accounts.spotify.com/authorize"
        private const val TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"
        private const val ME_ENDPOINT = "https://api.spotify.com/v1/me"
        private const val SCOPES = "user-read-private user-library-read playlist-read-private playlist-read-collaborative user-top-read"

        private val KEY_ACCESS_TOKEN = stringPreferencesKey("spotify_access_token")
        private val KEY_REFRESH_TOKEN = stringPreferencesKey("spotify_refresh_token")
        private val KEY_EXPIRES_AT = longPreferencesKey("spotify_expires_at")
        private val KEY_DISPLAY_NAME = stringPreferencesKey("spotify_display_name")
        private val KEY_PKCE_VERIFIER = stringPreferencesKey("spotify_pkce_verifier")
        private val KEY_OAUTH_STATE = stringPreferencesKey("spotify_oauth_state")
    }

    private val store = context.applicationContext.spotifyAuthStore

    fun getClientId(): String {
        val raw = runCatching { BuildConfig.SPOTIFY_CLIENT_ID }.getOrDefault("").trim()
        return if (raw.isBlank() || raw == "YOUR_SPOTIFY_CLIENT_ID") "" else raw
    }

    fun isClientConfigured(): Boolean = getClientId().isNotEmpty()

    val sessionStateFlow: Flow<SpotifySessionState> = store.data.map { prefs ->
        val token = prefs[KEY_ACCESS_TOKEN].orEmpty()
        val refresh = prefs[KEY_REFRESH_TOKEN].orEmpty()
        val expiresAt = prefs[KEY_EXPIRES_AT] ?: 0L
        val configured = isClientConfigured()
        val connected = configured && (token.isNotBlank() || refresh.isNotBlank())
        SpotifySessionState(
            isConfigured = configured,
            isConnected = connected,
            displayName = prefs[KEY_DISPLAY_NAME].orEmpty(),
            hasValidToken = token.isNotBlank() && System.currentTimeMillis() < expiresAt - 30_000L
        )
    }

    /**
     * Generates a fresh PKCE verifier + S256 challenge + CSRF state nonce, persists them
     * privately, and returns a browser Intent to launch Spotify authorization.
     */
    suspend fun buildAuthorizeIntent(): Result<Intent> {
        val clientId = getClientId()
        if (clientId.isEmpty()) {
            return Result.failure(
                IllegalStateException("Add SPOTIFY_CLIENT_ID in AI Studio Secrets panel to connect Spotify.")
            )
        }
        val verifier = generateRandomUrlSafe(64)
        val challenge = sha256Base64Url(verifier)
        val state = generateRandomUrlSafe(24)

        store.edit { prefs ->
            prefs[KEY_PKCE_VERIFIER] = verifier
            prefs[KEY_OAUTH_STATE] = state
        }

        val uri = Uri.parse(AUTH_ENDPOINT).buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("show_dialog", "true")
            .build()

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return Result.success(intent)
    }

    /**
     * Validates the auraplay://spotify-callback URI, verifies CSRF state, and exchanges
     * the authorization code + PKCE verifier for real Spotify OAuth tokens.
     */
    suspend fun handleAuthCallback(callbackUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        if (callbackUri.scheme != "auraplay" || callbackUri.host != "spotify-callback") {
            return@withContext Result.failure(IllegalArgumentException("Invalid Spotify callback URI"))
        }
        val errorParam = callbackUri.getQueryParameter("error")
        if (!errorParam.isNullOrBlank()) {
            return@withContext Result.failure(IllegalStateException("Spotify sign-in cancelled ($errorParam)"))
        }
        val code = callbackUri.getQueryParameter("code")?.trim().orEmpty()
        val returnedState = callbackUri.getQueryParameter("state")?.trim().orEmpty()
        if (code.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Missing Spotify authorization code"))
        }

        val prefs = store.data.first()
        val expectedState = prefs[KEY_OAUTH_STATE].orEmpty()
        val verifier = prefs[KEY_PKCE_VERIFIER].orEmpty()
        if (expectedState.isEmpty() || returnedState != expectedState || verifier.isEmpty()) {
            return@withContext Result.failure(SecurityException("Spotify OAuth state verification failed"))
        }

        val clientId = getClientId()
        if (clientId.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("SPOTIFY_CLIENT_ID is not configured"))
        }

        val formBody = buildFormBody(
            mapOf(
                "client_id" to clientId,
                "grant_type" to "authorization_code",
                "code" to code,
                "redirect_uri" to REDIRECT_URI,
                "code_verifier" to verifier
            )
        )

        val tokenJson = postFormJson(TOKEN_ENDPOINT, formBody)
            ?: return@withContext Result.failure(IllegalStateException("Could not exchange Spotify token"))

        val accessToken = tokenJson.optString("access_token", "").trim()
        val refreshToken = tokenJson.optString("refresh_token", "").trim()
        val expiresIn = tokenJson.optLong("expires_in", 3600L)
        if (accessToken.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Spotify did not return an access token"))
        }

        val displayName = fetchUserDisplayName(accessToken).ifBlank { "Spotify Listener" }
        store.edit { editPrefs ->
            editPrefs[KEY_ACCESS_TOKEN] = accessToken
            if (refreshToken.isNotBlank()) {
                editPrefs[KEY_REFRESH_TOKEN] = refreshToken
            }
            editPrefs[KEY_EXPIRES_AT] = System.currentTimeMillis() + expiresIn * 1000L
            editPrefs[KEY_DISPLAY_NAME] = displayName
            editPrefs.remove(KEY_PKCE_VERIFIER)
            editPrefs.remove(KEY_OAUTH_STATE)
        }
        Result.success(displayName)
    }

    /**
     * Returns a valid Bearer access token, automatically refreshing via PKCE refresh_token if expired.
     */
    suspend fun getValidAccessToken(): String? = withContext(Dispatchers.IO) {
        val clientId = getClientId()
        if (clientId.isEmpty()) return@withContext null

        val prefs = store.data.first()
        val currentToken = prefs[KEY_ACCESS_TOKEN].orEmpty()
        val expiresAt = prefs[KEY_EXPIRES_AT] ?: 0L
        if (currentToken.isNotBlank() && System.currentTimeMillis() < expiresAt - 60_000L) {
            return@withContext currentToken
        }

        val refreshToken = prefs[KEY_REFRESH_TOKEN].orEmpty()
        if (refreshToken.isBlank()) return@withContext null

        val formBody = buildFormBody(
            mapOf(
                "client_id" to clientId,
                "grant_type" to "refresh_token",
                "refresh_token" to refreshToken
            )
        )
        val refreshed = postFormJson(TOKEN_ENDPOINT, formBody) ?: return@withContext null
        val newAccess = refreshed.optString("access_token", "").trim()
        val newRefresh = refreshed.optString("refresh_token", "").trim()
        val expiresIn = refreshed.optLong("expires_in", 3600L)
        if (newAccess.isBlank()) return@withContext null

        store.edit { editPrefs ->
            editPrefs[KEY_ACCESS_TOKEN] = newAccess
            if (newRefresh.isNotBlank()) {
                editPrefs[KEY_REFRESH_TOKEN] = newRefresh
            }
            editPrefs[KEY_EXPIRES_AT] = System.currentTimeMillis() + expiresIn * 1000L
        }
        newAccess
    }

    suspend fun disconnect() {
        store.edit { it.clear() }
    }

    private fun fetchUserDisplayName(accessToken: String): String {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(ME_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val obj = JSONObject(body)
                obj.optString("display_name", "").trim()
                    .ifBlank { obj.optString("id", "").trim() }
            } else ""
        } catch (_: Exception) {
            ""
        } finally {
            conn?.disconnect()
        }
    }

    private fun postFormJson(endpoint: String, formBody: String): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            val payload = formBody.toByteArray(Charsets.UTF_8)
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 12_000
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("Accept", "application/json")
                setFixedLengthStreamingMode(payload.size)
            }
            conn.outputStream.use { it.write(payload) }
            if (conn.responseCode in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(text)
            } else null
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun buildFormBody(params: Map<String, String>): String =
        params.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }

    private fun generateRandomUrlSafe(byteLength: Int): String {
        val bytes = ByteArray(byteLength)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
