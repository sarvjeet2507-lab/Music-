package com.example.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.example.data.local.TrackEntity
import com.example.data.remote.SaavnCatalogApi
import java.io.File

/**
 * Persistent 250 MB Media3 SimpleCache stored in internal filesDir so streamed
 * tracks (home, search, playlists, liked songs) automatically remain playable offline.
 */
@OptIn(UnstableApi::class)
object AuraMediaCache {

    private const val MAX_CACHE_BYTES = 250L * 1024L * 1024L

    @Volatile
    private var cacheInstance: SimpleCache? = null

    fun getSimpleCache(context: Context): SimpleCache {
        return cacheInstance ?: synchronized(this) {
            cacheInstance ?: run {
                val appContext = context.applicationContext
                val cacheDir = File(appContext.filesDir, "aura_media_cache").apply {
                    if (!exists()) mkdirs()
                }
                val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
                val dbProvider = StandaloneDatabaseProvider(appContext)
                SimpleCache(cacheDir, evictor, dbProvider).also { cacheInstance = it }
            }
        }
    }

    fun buildCacheDataSourceFactory(
        context: Context,
        upstreamFactory: DataSource.Factory
    ): CacheDataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(getSimpleCache(context))
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private fun cacheUrlVariants(rawUrl: String): List<String> {
        val variants = LinkedHashSet<String>()
        variants.add(rawUrl)
        val lowUrl = SaavnCatalogApi.toLowBandwidthStreamUrl(rawUrl)
        variants.add(lowUrl)
        when {
            rawUrl.contains("_320.mp4") -> variants.add(rawUrl.replace("_320.mp4", "_160.mp4"))
            rawUrl.contains("_160.mp4") -> variants.add(rawUrl.replace("_160.mp4", "_320.mp4"))
            rawUrl.contains("_96.mp4") -> {
                variants.add(rawUrl.replace("_96.mp4", "_160.mp4"))
                variants.add(rawUrl.replace("_96.mp4", "_320.mp4"))
            }
        }
        return variants.toList()
    }

    fun isTrackCachedOnDisk(context: Context, track: TrackEntity): Boolean {
        val url = track.streamUrl
        if (!url.startsWith("https://")) return false
        return runCatching {
            val cache = getSimpleCache(context)
            cacheUrlVariants(url).any { variant ->
                cache.getCachedBytes(variant, 0L, 64_000L) > 16_384L
            }
        }.getOrDefault(false)
    }

    fun resolveBestCachedStreamUrl(context: Context, rawUrl: String): String {
        if (!rawUrl.startsWith("https://")) return rawUrl
        return runCatching {
            val cache = getSimpleCache(context)
            cacheUrlVariants(rawUrl).firstOrNull { variant ->
                cache.getCachedBytes(variant, 0L, 64_000L) > 16_384L
            } ?: rawUrl
        }.getOrDefault(rawUrl)
    }
}
