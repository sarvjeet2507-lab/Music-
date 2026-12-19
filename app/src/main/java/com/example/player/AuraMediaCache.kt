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

    fun isTrackCachedOnDisk(context: Context, track: TrackEntity): Boolean {
        val url = track.streamUrl
        if (!url.startsWith("https://")) return false
        return runCatching {
            val cache = getSimpleCache(context)
            val lowUrl = SaavnCatalogApi.toLowBandwidthStreamUrl(url)
            cache.getCachedBytes(url, 0L, 64_000L) > 16_384L ||
                (lowUrl != url && cache.getCachedBytes(lowUrl, 0L, 64_000L) > 16_384L)
        }.getOrDefault(false)
    }

    fun resolveBestCachedStreamUrl(context: Context, rawUrl: String): String {
        if (!rawUrl.startsWith("https://")) return rawUrl
        return runCatching {
            val cache = getSimpleCache(context)
            if (cache.getCachedBytes(rawUrl, 0L, 64_000L) > 16_384L) {
                rawUrl
            } else {
                val lowUrl = SaavnCatalogApi.toLowBandwidthStreamUrl(rawUrl)
                if (lowUrl != rawUrl && cache.getCachedBytes(lowUrl, 0L, 64_000L) > 16_384L) {
                    lowUrl
                } else {
                    rawUrl
                }
            }
        }.getOrDefault(rawUrl)
    }
}
