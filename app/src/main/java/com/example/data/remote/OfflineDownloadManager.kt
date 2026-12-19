package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.TrackEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class OfflineFileResult(
    val localPath: String,
    val sizeBytes: Long
)

class OfflineDownloadManager(private val context: Context) {

    private val offlineDir: File
        get() = File(context.filesDir, "offline_tracks").apply {
            if (!exists()) mkdirs()
        }

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    suspend fun downloadTrack(track: TrackEntity): Result<OfflineFileResult> = withContext(Dispatchers.IO) {
        if (!track.streamUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Only secure HTTPS streams can be cached offline."))
        }

        val safeName = track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val ext = when {
            track.streamUrl.contains(".m4a", ignoreCase = true) -> "m4a"
            track.streamUrl.contains(".ogg", ignoreCase = true) -> "ogg"
            track.streamUrl.contains(".wav", ignoreCase = true) -> "wav"
            else -> "mp3"
        }
        val finalFile = File(offlineDir, "$safeName.$ext")
        val tempFile = File(offlineDir, "$safeName.$ext.tmp")

        if (finalFile.exists() && finalFile.length() > 1024L) {
            return@withContext Result.success(OfflineFileResult(finalFile.absolutePath, finalFile.length()))
        }

        _downloadProgress.update { it + (track.id to 0.02f) }

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(track.streamUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "AuraPlay/1.0 Android")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Download failed with HTTP $code"))
            }

            val totalBytes = connection.contentLengthLong
            var downloadedBytes = 0L
            val buffer = ByteArray(32 * 1024)

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).buffered(32 * 1024).use { output ->
                    var read = input.read(buffer)
                    var lastReportTime = 0L
                    var lastProgress = -1f
                    while (read != -1) {
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        val now = System.currentTimeMillis()
                        if (now - lastReportTime >= 220L) {
                            val progress = if (totalBytes > 0L) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0.05f, 0.99f)
                            } else {
                                ((downloadedBytes % 1_000_000L) / 1_000_000f).coerceIn(0.15f, 0.9f)
                            }
                            if (kotlin.math.abs(progress - lastProgress) >= 0.02f) {
                                lastReportTime = now
                                lastProgress = progress
                                _downloadProgress.update { it + (track.id to progress) }
                            }
                        }
                        read = input.read(buffer)
                    }
                    output.flush()
                }
            }

            if (downloadedBytes < 1024L) {
                tempFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded audio file was empty."))
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            Result.success(OfflineFileResult(finalFile.absolutePath, finalFile.length()))
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Exception) {
            tempFile.delete()
            Result.failure(e)
        } finally {
            connection?.disconnect()
            _downloadProgress.update { it - track.id }
        }
    }

    suspend fun copyDocumentUriToOffline(uri: Uri, trackId: String): Result<Pair<OfflineFileResult, String>> =
        withContext(Dispatchers.IO) {
            try {
                val displayName = resolveDisplayName(uri) ?: "Imported Audio"
                val safeName = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val ext = displayName.substringAfterLast('.', "mp3").lowercase().take(5)
                val destFile = File(offlineDir, "${safeName}.$ext")

                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected audio file."))

                if (destFile.length() == 0L) {
                    destFile.delete()
                    return@withContext Result.failure(IllegalStateException("Selected audio file is empty."))
                }

                val cleanTitle = displayName.substringBeforeLast('.').ifBlank { displayName }
                Result.success(OfflineFileResult(destFile.absolutePath, destFile.length()) to cleanTitle)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun deleteOfflineFile(localPath: String?): Boolean {
        if (localPath.isNullOrBlank()) return false
        return try {
            val file = File(localPath)
            if (file.exists()) file.delete() else true
        } catch (_: Exception) {
            false
        }
    }

    fun calculateTotalOfflineBytes(): Long {
        val dir = offlineDir
        return dir.listFiles()
            ?.filter { it.isFile && !it.name.endsWith(".tmp") }
            ?.sumOf { it.length() }
            ?: 0L
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        } catch (_: Exception) {
            null
        }
    }

    private fun openRedirectedHttpsConnection(startUrl: String): HttpURLConnection? {
        var currentUrl = startUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 25_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "AuraPlay/1.0 Android")
            }
            val code = conn.responseCode
            if (code in 301..308) {
                val nextLocation = conn.getHeaderField("Location")
                conn.disconnect()
                if (nextLocation.isNullOrBlank()) return null
                currentUrl = if (nextLocation.startsWith("https://")) {
                    nextLocation
                } else if (nextLocation.startsWith("/")) {
                    val base = URL(currentUrl)
                    "https://${base.host}$nextLocation"
                } else {
                    return null
                }
            } else {
                return conn
            }
        }
        return null
    }
}
