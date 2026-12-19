package com.example.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

object ArtworkCache {
    private const val MAX_ARTWORK_DIM_PX = 480
    private const val MAX_CACHE_BYTES = 48L * 1024L * 1024L

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L) / 16L).toInt().coerceIn(4 * 1024, 16 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<Bitmap?>>()

    @Volatile
    private var prunedThisSession = false

    fun getMemoryCached(url: String): Bitmap? {
        if (url.isBlank()) return null
        return memoryCache.get(url)
    }

    suspend fun loadBitmap(context: Context, url: String): Bitmap? {
        if (!url.startsWith("https://")) return null
        memoryCache.get(url)?.let { return it }

        val existing = inFlight[url]
        if (existing != null) {
            return existing.await()
        }

        val deferred = CompletableDeferred<Bitmap?>()
        val prev = inFlight.putIfAbsent(url, deferred)
        if (prev != null) {
            return prev.await()
        }

        return try {
            val loaded = withContext(Dispatchers.IO) {
                val cacheDir = File(context.cacheDir, "art_cache").apply {
                    if (!exists()) mkdirs()
                }
                if (!prunedThisSession) {
                    prunedThisSession = true
                    pruneCacheDirIfNeeded(cacheDir)
                }
                val file = File(cacheDir, "${sha256Short(url)}.jpg")

                if (file.exists() && file.length() > 512L) {
                    val decoded = decodeSampledFile(file.absolutePath, MAX_ARTWORK_DIM_PX)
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
                        useCaches = true
                    }
                    if (conn.responseCode in 200..299) {
                        val contentLen = conn.contentLength.coerceIn(0, 2 * 1024 * 1024)
                        val bytesOut = ByteArrayOutputStream(if (contentLen > 0) contentLen else 16 * 1024)
                        val buf = ByteArray(8 * 1024)
                        conn.inputStream.use { input ->
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                bytesOut.write(buf, 0, read)
                                if (bytesOut.size() > 4 * 1024 * 1024) break
                            }
                        }
                        val bytes = bytesOut.toByteArray()
                        val decoded = decodeSampledBytes(bytes, MAX_ARTWORK_DIM_PX)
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
            deferred.complete(loaded)
            loaded
        } catch (t: Throwable) {
            deferred.complete(null)
            null
        } finally {
            inFlight.remove(url, deferred)
        }
    }

    private fun decodeSampledFile(path: String, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(path, opts)
    }

    private fun decodeSampledBytes(bytes: ByteArray, maxDim: Int): Bitmap? {
        if (bytes.isEmpty()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        if (width > maxDim || height > maxDim) {
            val halfW = width / 2
            val halfH = height / 2
            while ((halfW / inSampleSize) >= maxDim && (halfH / inSampleSize) >= maxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun pruneCacheDirIfNeeded(cacheDir: File) {
        runCatching {
            val files = cacheDir.listFiles()?.filter { it.isFile } ?: return
            var totalBytes = files.sumOf { it.length() }
            if (totalBytes <= MAX_CACHE_BYTES) return
            val oldestFirst = files.sortedBy { it.lastModified() }
            for (f in oldestFirst) {
                if (totalBytes <= MAX_CACHE_BYTES * 3 / 4) break
                val len = f.length()
                if (f.delete()) totalBytes -= len
            }
        }
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
