package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import com.example.MainActivity
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.remote.ArtworkCache
import com.example.player.AuraPlaybackService
import com.example.ui.components.artworkDrawableForKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

class AuraMusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        activeUpdateJob?.cancel()
        activeUpdateJob = scope.launch {
            try {
                updateWidgetIds(context.applicationContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pendingResult = goAsync()
        activeUpdateJob?.cancel()
        activeUpdateJob = scope.launch {
            try {
                updateWidgetIds(context.applicationContext, appWidgetManager, intArrayOf(appWidgetId))
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        activeUpdateJob?.cancel()
        activeUpdateJob = null
        cachedGlassBackdropFull = null
        cachedGlassBackdropCompact = null
        cachedArtBitmap = null
        cachedArtKey = null
        lastDispatchedSignature = null
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGETS) {
            val pendingResult = goAsync()
            activeUpdateJob?.cancel()
            activeUpdateJob = scope.launch {
                try {
                    val appContext = context.applicationContext
                    val mgr = AppWidgetManager.getInstance(appContext)
                    val ids = mgr.getAppWidgetIds(ComponentName(appContext, AuraMusicWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        updateWidgetIds(appContext, mgr, ids)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGETS = "com.example.auraplay.ACTION_REFRESH_WIDGETS"
        private const val PREFS_NAME = "auraplay_widget_state"
        private const val KEY_TRACK_ID = "track_id"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_ALBUM = "album"
        private const val KEY_ARTWORK_URL = "artwork_url"
        private const val KEY_LOCAL_ART_KEY = "local_art_key"
        private const val KEY_IS_PLAYING = "is_playing"
        private const val KEY_POSITION_MS = "position_ms"
        private const val KEY_DURATION_MS = "duration_ms"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile
        private var activeUpdateJob: Job? = null

        @Volatile
        private var cachedGlassBackdropFull: Bitmap? = null

        @Volatile
        private var cachedGlassBackdropCompact: Bitmap? = null

        @Volatile
        private var cachedArtKey: String? = null

        @Volatile
        private var cachedArtBitmap: Bitmap? = null

        @Volatile
        private var lastDispatchedSignature: String? = null

        @Volatile
        private var lastProgressPushMs: Long = 0L

        data class WidgetSnapshot(
            val trackId: String,
            val title: String,
            val artist: String,
            val album: String,
            val artworkUrl: String,
            val localArtworkKey: String,
            val isPlaying: Boolean,
            val positionMs: Long,
            val durationMs: Long
        )

        fun syncState(
            context: Context,
            track: TrackEntity?,
            isPlaying: Boolean,
            positionMs: Long,
            durationMs: Long,
            force: Boolean = false
        ) {
            val appContext = context.applicationContext
            val mgr = AppWidgetManager.getInstance(appContext)
            val ids = mgr.getAppWidgetIds(ComponentName(appContext, AuraMusicWidgetProvider::class.java))
            if (!force && ids.isEmpty()) return

            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val resolvedTitle = track?.title?.takeIf { it.isNotBlank() }
                ?: prefs.getString(KEY_TITLE, null)
                ?: appContext.getString(R.string.widget_default_title)
            val resolvedArtist = track?.artist?.takeIf { it.isNotBlank() }
                ?: prefs.getString(KEY_ARTIST, null)
                ?: appContext.getString(R.string.widget_default_artist)
            val resolvedAlbum = track?.album?.takeIf { it.isNotBlank() }
                ?: prefs.getString(KEY_ALBUM, null)
                ?: "AuraPlay"
            val resolvedArtUrl = track?.artworkUrl ?: prefs.getString(KEY_ARTWORK_URL, "").orEmpty()
            val resolvedLocalKey = track?.localArtworkKey?.takeIf { it.isNotBlank() }
                ?: prefs.getString(KEY_LOCAL_ART_KEY, "aurora")
                ?: "aurora"
            val resolvedDuration = durationMs.takeIf { it > 1_000L }
                ?: track?.durationMs?.takeIf { it > 1_000L }
                ?: prefs.getLong(KEY_DURATION_MS, 0L)
            val resolvedPos = positionMs.coerceAtLeast(0L)

            val signature = "$resolvedTitle|$resolvedArtist|$resolvedArtUrl|$resolvedLocalKey|$isPlaying"
            val now = System.currentTimeMillis()
            val signatureChanged = signature != lastDispatchedSignature
            if (!force && !signatureChanged && (!isPlaying || (now - lastProgressPushMs) < 20_000L)) {
                return
            }

            prefs.edit()
                .putString(KEY_TRACK_ID, track?.id ?: prefs.getString(KEY_TRACK_ID, "").orEmpty())
                .putString(KEY_TITLE, resolvedTitle)
                .putString(KEY_ARTIST, resolvedArtist)
                .putString(KEY_ALBUM, resolvedAlbum)
                .putString(KEY_ARTWORK_URL, resolvedArtUrl)
                .putString(KEY_LOCAL_ART_KEY, resolvedLocalKey)
                .putBoolean(KEY_IS_PLAYING, isPlaying)
                .putLong(KEY_POSITION_MS, resolvedPos)
                .putLong(KEY_DURATION_MS, resolvedDuration)
                .apply()

            if (ids.isEmpty()) return

            lastDispatchedSignature = signature
            lastProgressPushMs = now

            activeUpdateJob?.cancel()
            activeUpdateJob = scope.launch {
                updateWidgetIds(appContext, mgr, ids)
            }
        }

        private fun readSnapshot(context: Context): WidgetSnapshot {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return WidgetSnapshot(
                trackId = prefs.getString(KEY_TRACK_ID, "").orEmpty(),
                title = prefs.getString(KEY_TITLE, null)
                    ?: context.getString(R.string.widget_default_title),
                artist = prefs.getString(KEY_ARTIST, null)
                    ?: context.getString(R.string.widget_default_artist),
                album = prefs.getString(KEY_ALBUM, "AuraPlay") ?: "AuraPlay",
                artworkUrl = prefs.getString(KEY_ARTWORK_URL, "").orEmpty(),
                localArtworkKey = prefs.getString(KEY_LOCAL_ART_KEY, "aurora") ?: "aurora",
                isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false),
                positionMs = prefs.getLong(KEY_POSITION_MS, 0L),
                durationMs = prefs.getLong(KEY_DURATION_MS, 0L)
            )
        }

        private suspend fun updateWidgetIds(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val snapshot = readSnapshot(context)
            val useNativeOutline = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val glassFull = if (useNativeOutline) null else getOrCreateWaterGlassBackdrop(context, compact = false)
            val glassCompact = if (useNativeOutline) null else getOrCreateWaterGlassBackdrop(context, compact = true)
            val artworkBitmap = loadRoundedArtworkBitmap(context, snapshot.artworkUrl, snapshot.localArtworkKey)

            appWidgetIds.forEach { widgetId ->
                val fullRv = buildRemoteViews(
                    context = context,
                    layoutResId = R.layout.widget_aura_player,
                    snapshot = snapshot,
                    glassBackdrop = glassFull,
                    artworkBitmap = artworkBitmap
                )
                val compactRv = buildRemoteViews(
                    context = context,
                    layoutResId = R.layout.widget_aura_player_compact,
                    snapshot = snapshot,
                    glassBackdrop = glassCompact,
                    artworkBitmap = artworkBitmap
                )

                val finalViews = if (useNativeOutline) {
                    RemoteViews(
                        mapOf(
                            SizeF(220f, 54f) to compactRv,
                            SizeF(220f, 110f) to fullRv
                        )
                    )
                } else {
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val maxHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 110)
                    val minHeightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                    if (maxHeightDp < 96 || minHeightDp < 84) compactRv else fullRv
                }

                runCatching {
                    appWidgetManager.updateAppWidget(widgetId, finalViews)
                }
            }
        }

        private fun buildRemoteViews(
            context: Context,
            layoutResId: Int,
            snapshot: WidgetSnapshot,
            glassBackdrop: Bitmap?,
            artworkBitmap: Bitmap?
        ): RemoteViews {
            val rv = RemoteViews(context.packageName, layoutResId)

            rv.setTextViewText(R.id.widget_track_title, snapshot.title)
            rv.setTextViewText(R.id.widget_track_artist, snapshot.artist)

            if (glassBackdrop != null) {
                rv.setImageViewBitmap(R.id.widget_glass_backdrop, glassBackdrop)
            }

            if (artworkBitmap != null) {
                rv.setImageViewBitmap(R.id.widget_artwork, artworkBitmap)
            } else {
                rv.setImageViewResource(
                    R.id.widget_artwork,
                    artworkDrawableForKey(snapshot.localArtworkKey)
                )
            }

            rv.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )
            rv.setViewVisibility(
                R.id.widget_play_halo,
                if (snapshot.isPlaying) View.VISIBLE else View.GONE
            )

            if (layoutResId == R.layout.widget_aura_player) {
                rv.setTextViewText(
                    R.id.widget_status_badge,
                    context.getString(
                        if (snapshot.isPlaying) R.string.widget_status_playing else R.string.widget_status_ready
                    )
                )
                val timeLabel = formatWidgetTime(snapshot.positionMs, snapshot.durationMs)
                rv.setTextViewText(R.id.widget_time_label, timeLabel)
                val progress = if (snapshot.durationMs > 0L) {
                    ((snapshot.positionMs.toDouble() / snapshot.durationMs.toDouble()) * 1000.0)
                        .toInt()
                        .coerceIn(0, 1000)
                } else {
                    0
                }
                rv.setProgressBar(R.id.widget_progress, 1000, progress, false)
            }

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                100,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)

            rv.setOnClickPendingIntent(
                R.id.widget_btn_prev,
                buildServicePendingIntent(context, AuraPlaybackService.ACTION_WIDGET_PREV, 101)
            )
            rv.setOnClickPendingIntent(
                R.id.widget_btn_play_pause,
                buildServicePendingIntent(context, AuraPlaybackService.ACTION_WIDGET_TOGGLE_PLAY, 102)
            )
            rv.setOnClickPendingIntent(
                R.id.widget_btn_next,
                buildServicePendingIntent(context, AuraPlaybackService.ACTION_WIDGET_NEXT, 103)
            )

            return rv
        }

        private fun buildServicePendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, AuraPlaybackService::class.java).apply {
                this.action = action
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(context, requestCode, intent, flags)
            } else {
                PendingIntent.getService(context, requestCode, intent, flags)
            }
        }

        private fun formatWidgetTime(positionMs: Long, durationMs: Long): String {
            fun fmt(ms: Long): String {
                val totalSec = (ms / 1000L).coerceAtLeast(0L)
                val min = totalSec / 60L
                val sec = totalSec % 60L
                return String.format(Locale.US, "%d:%02d", min, sec)
            }
            return if (durationMs > 1_000L) "${fmt(positionMs)} / ${fmt(durationMs)}" else fmt(positionMs)
        }

        private fun getOrCreateWaterGlassBackdrop(context: Context, compact: Boolean): Bitmap? {
            val existing = if (compact) cachedGlassBackdropCompact else cachedGlassBackdropFull
            existing?.let { if (!it.isRecycled) return it }
            return runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                val raw = BitmapFactory.decodeResource(
                    context.resources,
                    R.drawable.img_dock_water_glass_1797272288577,
                    opts
                ) ?: return null
                val width = if (compact) 360 else 320
                val height = if (compact) 72 else 144
                val corner = if (compact) 34f else 36f
                val rounded = toRoundedBitmap(
                    source = raw,
                    targetWidth = width,
                    targetHeight = height,
                    cornerRadiusPx = corner,
                    tintColor = Color.parseColor("#FF106480")
                )
                if (rounded !== raw) raw.recycle()
                if (compact) cachedGlassBackdropCompact = rounded else cachedGlassBackdropFull = rounded
                rounded
            }.getOrNull()
        }

        private suspend fun loadRoundedArtworkBitmap(
            context: Context,
            artworkUrl: String,
            localKey: String
        ): Bitmap? {
            val cacheKey = "$artworkUrl|$localKey"
            if (cachedArtKey == cacheKey) {
                cachedArtBitmap?.let { if (!it.isRecycled) return it }
            }
            val raw: Bitmap? = if (artworkUrl.startsWith("https://")) {
                ArtworkCache.getMemoryCached(artworkUrl)
                    ?: ArtworkCache.loadBitmap(context, artworkUrl)
            } else {
                null
            } ?: decodeDrawableBitmap(context, artworkDrawableForKey(localKey))

            val rounded = raw?.let {
                toRoundedBitmap(
                    source = it,
                    targetWidth = 144,
                    targetHeight = 144,
                    cornerRadiusPx = 24f,
                    tintColor = null
                )
            }
            if (rounded != null) {
                cachedArtKey = cacheKey
                cachedArtBitmap = rounded
            }
            return rounded
        }

        private fun decodeDrawableBitmap(context: Context, @DrawableRes resId: Int): Bitmap? {
            return runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeResource(context.resources, resId, opts)
            }.getOrNull()
        }

        private fun toRoundedBitmap(
            source: Bitmap,
            targetWidth: Int,
            targetHeight: Int,
            cornerRadiusPx: Float,
            tintColor: Int?
        ): Bitmap {
            val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val rect = Rect(0, 0, targetWidth, targetHeight)
            val rectF = RectF(rect)

            canvas.drawARGB(0, 0, 0, 0)
            canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            if (tintColor != null) {
                paint.colorFilter = PorterDuffColorFilter(tintColor, PorterDuff.Mode.MULTIPLY)
            }

            val srcRatio = source.width.toFloat() / source.height.coerceAtLeast(1).toFloat()
            val dstRatio = targetWidth.toFloat() / targetHeight.coerceAtLeast(1).toFloat()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (source.height * dstRatio).toInt().coerceIn(1, source.width)
                val left = (source.width - cropW) / 2
                Rect(left, 0, left + cropW, source.height)
            } else {
                val cropH = (source.width / dstRatio).toInt().coerceIn(1, source.height)
                val top = (source.height - cropH) / 2
                Rect(0, top, source.width, top + cropH)
            }

            canvas.drawBitmap(source, srcRect, rect, paint)
            return output
        }
    }
}
