package com.example.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.data.MusicRepository
import com.example.data.local.StarterCatalog
import com.example.widget.AuraMusicWidgetProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import android.media.MediaCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class AuraPlaybackService : MediaSessionService() {

    companion object {
        const val COMMAND_SET_SOUND_PROFILE = "com.example.auraplay.SET_SOUND_PROFILE"
        const val ARG_PROFILE_NAME = "profile_name"
        const val ARG_DOLBY_ATMOS = "dolby_atmos"
        const val EXTRA_AUDIO_SESSION_ID = "aura_audio_session_id"

        const val ACTION_WIDGET_TOGGLE_PLAY = "com.example.auraplay.WIDGET_TOGGLE_PLAY"
        const val ACTION_WIDGET_NEXT = "com.example.auraplay.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "com.example.auraplay.WIDGET_PREV"

        private const val WIDGET_CHANNEL_ID = "auraplay_playback_channel"
        private const val WIDGET_BOOTSTRAP_NOTIF_ID = 1001
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private val ultraSmoothEngine = UltraSmoothAudioEngine()
    private var activeSoundProfile: SoundQualityProfile = SoundQualityProfile.ULTRA_HD
    private var activeDolbyAtmos: Boolean = false
    private var codecRecoveryAttempts: Int = 0
    private var codecRecoveryJob: Job? = null

    override fun onCreate() {
        super.onCreate()

        // Follow cross-host/protocol HTTPS redirects & sustain weak 1-bar signal retries
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .setUserAgent("AuraPlay/1.0 Android")

        val upstreamDataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
        val cacheDataSourceFactory = AuraMediaCache.buildCacheDataSourceFactory(this, upstreamDataSourceFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(cacheDataSourceFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(6))

        // Audio-only RenderersFactory: skip video MediaCodec allocation completely and enable
        // automatic decoder fallback so MediaResourceManager codec reclamation never breaks playback.
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildVideoRenderers(
                context: Context,
                extensionRendererMode: Int,
                mediaCodecSelector: androidx.media3.exoplayer.mediacodec.MediaCodecSelector,
                enableDecoderFallback: Boolean,
                eventHandler: android.os.Handler,
                eventListener: androidx.media3.exoplayer.video.VideoRendererEventListener,
                allowedVideoJoiningTimeMs: Long,
                out: ArrayList<androidx.media3.exoplayer.Renderer>
            ) {
                // Intentionally no-op: audio-only player should never claim scarce hardware video codecs
            }

            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(true)
                    .build()
            }
        }
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        // Weak-signal resilient buffer strategy: starts fast (0.9s) even on 1-bar mobile links
        // and holds up to 60s ahead + 15s back-buffer to eliminate micro-stutters.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                18_000,
                60_000,
                900,
                1_800
            )
            .setBackBuffer(15_000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setSpatializationBehavior(C.SPATIALIZATION_BEHAVIOR_AUTO)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.skipSilenceEnabled = false

        // Attach UltraSmoothAudioEngine & Widget sync automatically on playback events
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                ultraSmoothEngine.attachToSession(audioSessionId, activeSoundProfile, activeDolbyAtmos)
                mediaSession?.setSessionExtras(Bundle().apply {
                    putInt(EXTRA_AUDIO_SESSION_ID, audioSessionId)
                })
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    codecRecoveryAttempts = 0
                }
                if (isPlaying && player.audioSessionId > 0) {
                    ultraSmoothEngine.attachToSession(player.audioSessionId, activeSoundProfile, activeDolbyAtmos)
                    mediaSession?.setSessionExtras(Bundle().apply {
                        putInt(EXTRA_AUDIO_SESSION_ID, player.audioSessionId)
                    })
                } else if (!isPlaying) {
                    ultraSmoothEngine.setActive(false)
                }
                syncWidgetFromPlayer(player, force = true)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    codecRecoveryAttempts = 0
                }
                syncWidgetFromPlayer(player, force = true)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val isLocalFile = mediaItem?.localConfiguration?.uri?.scheme == "file"
                player.setWakeMode(if (isLocalFile) C.WAKE_MODE_LOCAL else C.WAKE_MODE_NETWORK)
                val track = mediaItem?.let { AuraPlayerController.reconstructTrackFromMediaItem(it) }
                val isLofiVersion = track?.id?.startsWith("lofi_ver_") == true
                if (isLofiVersion) {
                    player.playbackParameters = PlaybackParameters(0.88f, 0.88f)
                } else if (player.playbackParameters.speed == 0.88f && player.playbackParameters.pitch == 0.88f) {
                    player.playbackParameters = PlaybackParameters.DEFAULT
                }
                syncWidgetFromPlayer(player, force = true)
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                // Release DSP effect handles cleanly if the underlying MediaCodec was reclaimed
                ultraSmoothEngine.release()
                syncWidgetFromPlayer(player, force = true)

                // Seamless automatic recovery if MediaCodec was reclaimed by Android resource manager
                if (isCodecReclaimOrDecoderError(error) &&
                    player.mediaItemCount > 0 &&
                    codecRecoveryAttempts < 3
                ) {
                    val attempt = ++codecRecoveryAttempts
                    val resumePos = player.currentPosition.coerceAtLeast(0L)
                    val resumeIdx = player.currentMediaItemIndex.coerceAtLeast(0)
                    val wasPlaying = player.playWhenReady || player.playbackState == Player.STATE_READY
                    codecRecoveryJob?.cancel()
                    codecRecoveryJob = serviceScope.launch(Dispatchers.Main) {
                        delay(150L * attempt)
                        runCatching {
                            player.stop()
                            if (resumeIdx < player.mediaItemCount) {
                                player.seekTo(resumeIdx, resumePos)
                            } else {
                                player.seekTo(resumePos)
                            }
                            player.prepare()
                            if (wasPlaying) {
                                player.play()
                            }
                            syncWidgetFromPlayer(player, force = true)
                        }
                    }
                }
            }
        })

        // Configure audio offload cleanly (disabled when DSP Ultra-Smooth profile is active so hardware EQ takes effect)
        applyOffloadForProfile(player, activeSoundProfile)

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sessionCallback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val base = super.onConnect(session, controller)
                val sessionCommands = base.availableSessionCommands.buildUpon()
                    .add(SessionCommand(COMMAND_SET_SOUND_PROFILE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .setAvailablePlayerCommands(base.availablePlayerCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == COMMAND_SET_SOUND_PROFILE) {
                    val name = args.getString(ARG_PROFILE_NAME).orEmpty()
                    val parsed = SoundQualityProfile.entries.firstOrNull { it.name == name }
                        ?: SoundQualityProfile.ULTRA_HD
                    if (args.containsKey(ARG_DOLBY_ATMOS)) {
                        activeDolbyAtmos = args.getBoolean(ARG_DOLBY_ATMOS, false)
                    }
                    activeSoundProfile = parsed
                    applyOffloadForProfile(player, parsed, activeDolbyAtmos)
                    if (player.audioSessionId > 0) {
                        ultraSmoothEngine.attachToSession(player.audioSessionId, parsed, activeDolbyAtmos)
                    } else {
                        ultraSmoothEngine.applyProfile(parsed, activeDolbyAtmos)
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(sessionCallback)
            .build()
    }

    private fun applyOffloadForProfile(
        player: ExoPlayer,
        profile: SoundQualityProfile,
        dolbyAtmos: Boolean = activeDolbyAtmos
    ) {
        val offloadMode = if (profile == SoundQualityProfile.FLAT && !dolbyAtmos) {
            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
        } else {
            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
        }
        val offloadPrefs = TrackSelectionParameters.AudioOffloadPreferences.Builder()
            .setAudioOffloadMode(offloadMode)
            .setIsGaplessSupportRequired(false)
            .setIsSpeedChangeSupportRequired(false)
            .build()

        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
            .setAudioOffloadPreferences(offloadPrefs)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val isWidgetAction = action == ACTION_WIDGET_TOGGLE_PLAY ||
            action == ACTION_WIDGET_NEXT ||
            action == ACTION_WIDGET_PREV

        if (isWidgetAction) {
            ensureBootstrapForegroundNotification()
        }

        val result = super.onStartCommand(intent, flags, startId)
        if (isWidgetAction) {
            handleWidgetAction(action)
        }
        return result
    }

    private fun ensureBootstrapForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(WIDGET_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    WIDGET_CHANNEL_ID,
                    getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            200,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, WIDGET_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_music_note)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.now_playing))
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setSilent(true)
            .build()

        runCatching {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(this, WIDGET_BOOTSTRAP_NOTIF_ID, notification, fgsType)
        }
    }

    private fun handleWidgetAction(action: String) {
        val player = mediaSession?.player ?: return
        if (player.mediaItemCount == 0) {
            serviceScope.launch {
                val restored = withContext(Dispatchers.IO) {
                    val repo = MusicRepository(applicationContext)
                    repo.ensureStarterData()
                    repo.loadLastPlaybackSnapshot()
                }
                val tracks = restored?.queue?.takeIf { it.isNotEmpty() }
                    ?: StarterCatalog.fullLengthMixes()
                if (tracks.isEmpty()) {
                    ServiceCompat.stopForeground(this@AuraPlaybackService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    return@launch
                }
                val baseIdx = (restored?.startIndex ?: 0).coerceIn(0, tracks.lastIndex)
                val targetIdx = when (action) {
                    ACTION_WIDGET_NEXT -> (baseIdx + 1) % tracks.size
                    ACTION_WIDGET_PREV -> if (baseIdx > 0) baseIdx - 1 else tracks.lastIndex
                    else -> baseIdx
                }
                val startPos = if (action == ACTION_WIDGET_TOGGLE_PLAY) {
                    (restored?.positionMs ?: 0L).coerceAtLeast(0L)
                } else {
                    0L
                }
                val albumTitle = restored?.albumTitle
                player.setMediaItems(
                    tracks.map { AuraPlayerController.buildMediaItem(it, albumTitle) },
                    targetIdx,
                    startPos
                )
                player.prepare()
                player.play()
                syncWidgetFromPlayer(player, force = true)
            }
            return
        }

        when (action) {
            ACTION_WIDGET_TOGGLE_PLAY -> {
                val active = player.isPlaying ||
                    (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)
                if (active) {
                    player.pause()
                } else {
                    if (player.playbackState == Player.STATE_ENDED) {
                        player.seekTo(0L)
                    } else if (player.playbackState == Player.STATE_IDLE) {
                        player.prepare()
                    }
                    player.play()
                }
            }

            ACTION_WIDGET_NEXT -> {
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                } else if (player.mediaItemCount > 0) {
                    player.seekTo(0, 0L)
                }
                player.prepare()
                player.play()
            }

            ACTION_WIDGET_PREV -> {
                if (player.currentPosition > 4_000L) {
                    player.seekTo(0L)
                } else if (player.hasPreviousMediaItem()) {
                    player.seekToPreviousMediaItem()
                } else {
                    player.seekTo(0L)
                }
                player.prepare()
                player.play()
            }
        }
        syncWidgetFromPlayer(player, force = true)
    }

    private fun syncWidgetFromPlayer(player: Player, force: Boolean) {
        val currentItem = player.currentMediaItem ?: return
        val track = AuraPlayerController.reconstructTrackFromMediaItem(currentItem) ?: return
        val isActive = player.isPlaying ||
            (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)
        val rawDur = player.duration
        val durationMs = if (rawDur > 1_000L) rawDur else track.durationMs
        AuraMusicWidgetProvider.syncState(
            context = applicationContext,
            track = track,
            isPlaying = isActive,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = durationMs,
            force = force
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun isCodecReclaimOrDecoderError(error: androidx.media3.common.PlaybackException): Boolean {
        if (error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED ||
            error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_DECODING_FAILED ||
            error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
        ) {
            return true
        }
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth < 8) {
            if (cause is MediaCodec.CodecException) return true
            if (cause is IllegalStateException) {
                val msg = cause.message.orEmpty()
                if (msg.contains("codec", ignoreCase = true) || msg.contains("mediacodec", ignoreCase = true)) {
                    return true
                }
            }
            val msg = cause.message.orEmpty()
            if (msg.contains("Released by resource manager", ignoreCase = true) ||
                msg.contains("resource manager", ignoreCase = true) ||
                msg.contains("reclaimed", ignoreCase = true) ||
                msg.contains("0xfffffff4", ignoreCase = true) ||
                msg.contains("ResourceBusyException", ignoreCase = true) ||
                msg.contains("NO_MEMORY", ignoreCase = true)
            ) {
                return true
            }
            cause = cause.cause
            depth++
        }
        val topMsg = error.message.orEmpty()
        return topMsg.contains("Released by resource manager", ignoreCase = true) ||
            topMsg.contains("resource manager", ignoreCase = true) ||
            topMsg.contains("reclaimed", ignoreCase = true)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        ultraSmoothEngine.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
