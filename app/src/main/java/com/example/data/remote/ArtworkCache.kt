package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object ArtworkCache {
    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 16L).toInt().coerceIn(4 * 1024, 16 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun getMemoryCached(url: String): Bitmap? {
        if (url.isBlank()) return null
        return memoryCache.get(url)
    }

    suspend fun loadBitmap(context: Context, url: String): Bitmap? {
        if (!url.startsWith("https://")) return null
        memoryCache.get(url)?.let { return it }

        return withContext(Dispatchers.IO) {
            val cacheDir = File(context.cacheDir, "art_cache").apply {
                if (!exists()) mkdirs()
            }
            val file = File(cacheDir, "${sha256Short(url)}.jpg")

            if (file.exists() && file.length() > 512L) {
                val decoded = BitmapFactory.decodeFile(file.absolutePath)
                if (decoded != null) {
                    memoryCache.put(url, decoded)
                    return@withContext decoded
                }
            }

            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6_000
                    readTimeout = 8_000
                    instanceFollowRedirects = true
                }
                if (conn.responseCode in 200..299) {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (decoded != null) {
                        memoryCache.put(url, decoded)
                        runCatching {
                            FileOutputStream(file).use { it.write(bytes) }
                        }
                        return@withContext decoded
                    }
                }
                null
            } catch (_: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
