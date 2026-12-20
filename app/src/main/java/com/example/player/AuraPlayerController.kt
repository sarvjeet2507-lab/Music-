package com.example.player

import android.content.ComponentName
import android.content.Context
import android.media.MediaCodec
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import android.os.Bundle
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.data.local.TrackEntity
import com.example.data.local.TrackSourceType
import com.example.data.remote.SaavnCatalogApi
import com.example.widget.AuraMusicWidgetProvider
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

@OptIn(UnstableApi::class)
class AuraPlayerController(
    private val context: Context,
    private val onActualDurationResolved: (trackId: String, actualDurationMs: Long) -> Unit = { _, _ -> },
    private val onTrackStarted: (TrackEntity) -> Unit = {},
    private val onPlaybackSnapshotChanged: (
        track: TrackEntity,
        queue: List<TrackEntity>,
        positionMs: Long,
        albumTitle: String?
    ) -> Unit = { _, _, _, _ -> }
) {

    private data class PendingRestore(
        val tracks: List<TrackEntity>,
        val startIndex: Int,
        val positionMs: Long,
        val albumTitle: String?
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private var trackMap: MutableMap<String, TrackEntity> = mutableMapOf()
    private var currentQueue: List<TrackEntity> = emptyList()
    private var activeAlbumTitle: String? = null
    private var pendingRestore: PendingRestore? = null
    private var lastSnapshotPersistMs: Long = 0L
    private var positionPollJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var volumeFadeJob: Job? = null
    private var codecRecoveryJob: Job? = null
    private var isForegroundUiActive: Boolean = true
    private var ecoBatteryMode: Boolean = true
    private var autoNextEnabled: Boolean = true
    private var soundQualityProfile: SoundQualityProfile = SoundQualityProfile.ULTRA_HD
    private var dolbyAtmosEnabled: Boolean = false
    private var userSelectedSpeed: Float = 1.0f
    private var smoothFadeEnabled: Boolean = true
    private var consecutiveErrorSkips: Int = 0
    private var codecRecoveryAttempts: Int = 0
    private var lastRecordedPlayedId: String? = null
    private var activeForceOnlineStream: Boolean = false
    private val lowBitrateFallbackAttempted = HashSet<String>()

    @Volatile
    var isWeakNetwork: Boolean = false

    private var isOnlineProvider: () -> Boolean = { true }

    fun setIsOnlineProvider(provider: () -> Boolean) {
        isOnlineProvider = provider
    }

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _livePositionMs = MutableStateFlow(0L)
    val livePositionMs: StateFlow<Long> = _livePositionMs.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                consecutiveErrorSkips = 0
                codecRecoveryAttempts = 0
            }
            syncFromPlayer()
            persistSnapshotIfReady(force = true)
            updatePollingState()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            syncFromPlayer()
            updatePollingState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                consecutiveErrorSkips = 0
                codecRecoveryAttempts = 0
            } else if (playbackState == Player.STATE_ENDED && autoNextEnabled) {
                val c = mediaController
                if (c != null && c.mediaItemCount > 0) {
                    if (c.hasNextMediaItem()) {
                        c.seekToNextMediaItem()
                    } else {
                        c.seekTo(0, 0L)
                    }
                    c.prepare()
                    c.play()
                }
            }
            syncFromPlayer()
            updatePollingState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId
            val track = id?.let { trackMap[it] } ?: currentQueue.getOrNull(mediaController?.currentMediaItemIndex ?: -1)
            mediaController?.let { applyTrackAudioProfile(it, track) }
            syncFromPlayer()
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && !autoNextEnabled) {
                mediaController?.pause()
            } else {
                if (track != null && track.id != lastRecordedPlayedId) {
                    lastRecordedPlayedId = track.id
                    onTrackStarted(track)
                }
            }
            persistSnapshotIfReady(force = true)
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            // Immediately capture exact stream/file container duration as soon as ExoPlayer parses headers
            syncFromPlayer()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            syncFromPlayer()
            updatePollingState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncFromPlayer()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncFromPlayer()
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            syncFromPlayer()
        }

        override fun onPlayerError(error: PlaybackException) {
            val c = mediaController
            val isPlayAttemptActive = c?.playWhenReady == true ||
                _playbackState.value.isPlayRequested ||
                _playbackState.value.isPlaying ||
                _playbackState.value.isBuffering
            if (!isPlayAttemptActive) {
                // Never surface errors or auto-play while paused/idle (e.g. restored session)
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        isPlayRequested = false,
                        isBuffering = false
                    )
                }
                return
            }

            // Recover seamlessly when Android MediaResourceManager reclaims MediaCodec ("Released by resource manager")
            if (isCodecResourceReclaimedError(error) && c != null && codecRecoveryAttempts < 3) {
                codecRecoveryAttempts++
                val resumeIndex = c.currentMediaItemIndex.coerceAtLeast(0)
                val resumePos = c.currentPosition.coerceAtLeast(0L)
                codecRecoveryJob?.cancel()
                codecRecoveryJob = scope.launch {
                    delay(120L)
                    val active = mediaController ?: return@launch
                    runCatching {
                        active.stop()
                        if (resumeIndex < active.mediaItemCount) {
                            active.seekTo(resumeIndex, resumePos)
                        } else {
                            active.seekTo(resumePos)
                        }
                        active.prepare()
                        active.play()
                        syncFromPlayer()
                    }
                }
                return
            }

            // Recover cleanly if ExoPlayer's Sonic time-stretcher hits an internal buffer edge case
            val isSonicRuntimeError = error.cause is ArrayIndexOutOfBoundsException ||
                error.errorCode == PlaybackException.ERROR_CODE_UNSPECIFIED
            if (isSonicRuntimeError && c != null && c.playbackParameters != PlaybackParameters.DEFAULT) {
                val resumePos = c.currentPosition.coerceAtLeast(0L)
                c.playbackParameters = PlaybackParameters.DEFAULT
                c.seekTo(resumePos)
                c.prepare()
                c.play()
                syncFromPlayer()
                return
            }

            // Seamless weak-signal fallback: if a 320/160kbps stream stalls/fails on 1-bar cellular,
            // hot-swap that track to 96kbps AAC without skipping the user's selected song.
            val isNetworkIoError = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS
            if (isNetworkIoError && c != null) {
                val idx = c.currentMediaItemIndex.coerceAtLeast(0)
                val activeId = c.currentMediaItem?.mediaId
                val currentTrack = activeId?.let { trackMap[it] } ?: currentQueue.getOrNull(idx)
                val originalUrl = currentTrack?.streamUrl.orEmpty()
                val downgradedUrl = SaavnCatalogApi.toLowBandwidthStreamUrl(originalUrl)
                if (currentTrack != null &&
                    (activeForceOnlineStream || !hasValidLocalFile(currentTrack)) &&
                    downgradedUrl != originalUrl &&
                    lowBitrateFallbackAttempted.add(currentTrack.id)
                ) {
                    val fallbackTrack = currentTrack.copy(streamUrl = downgradedUrl)
                    trackMap[fallbackTrack.id] = fallbackTrack
                    currentQueue = currentQueue.map { if (it.id == fallbackTrack.id) fallbackTrack else it }
                    val resumePos = c.currentPosition.coerceAtLeast(0L)
                    if (idx < c.mediaItemCount) {
                        c.replaceMediaItem(
                            idx,
                            buildMediaItem(fallbackTrack, activeAlbumTitle, forceOnline = activeForceOnlineStream)
                        )
                        c.seekTo(idx, resumePos)
                    } else {
                        c.setMediaItem(
                            buildMediaItem(fallbackTrack, activeAlbumTitle, forceOnline = activeForceOnlineStream),
                            resumePos
                        )
                    }
                    c.prepare()
                    c.play()
                    syncFromPlayer()
                    return
                }
            }

            val canAutoSkip = autoNextEnabled && c != null && c.mediaItemCount > 1 && consecutiveErrorSkips < 3
            if (canAutoSkip) {
                consecutiveErrorSkips++
                _playbackState.update {
                    it.copy(errorMessage = "Track stream unavailable — auto-playing next song")
                }
                if (c.hasNextMediaItem()) {
                    c.seekToNextMediaItem()
                } else {
                    c.seekTo(0, 0L)
                }
                c.prepare()
                c.play()
                return
            }

            consecutiveErrorSkips = 0
            val friendly = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                    "No internet connection. Download tracks or switch to Offline Vault."
                else -> "Unable to play this track right now. Try another track or offline copy."
            }
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isPlayRequested = false,
                    isBuffering = false,
                    errorMessage = friendly
                )
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(
            context.applicationContext,
            ComponentName(context.applicationContext, AuraPlaybackService::class.java)
        )
        val future = MediaController.Builder(context.applicationContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    applyAudioOffload(ecoBatteryMode)
                    dispatchSoundProfileToService(soundQualityProfile)
                    if (controller.mediaItemCount == 0) {
                        applyPendingRestoreIfIdle(controller)
                    } else {
                        pendingRestore = null
                    }
                    syncFromPlayer()
                    updatePollingState()
                }
            },
            ContextCompat.getMainExecutor(context.applicationContext)
        )
    }

    fun setForegroundUiActive(active: Boolean) {
        isForegroundUiActive = active
        if (!active) {
            persistCurrentSnapshotNow()
        }
        updatePollingState()
    }

    /**
     * Restores the last active track & queue onto the Home screen Mini-Player after cold launch
     * or OS removal from Recent Apps, without ever overwriting an already-running playback service.
     */
    fun restoreLastPlayedQueue(
        tracks: List<TrackEntity>,
        startIndex: Int,
        positionMs: Long,
        albumTitle: String?
    ) {
        val playableTracks = tracks.filter { hasPlayableOfflineSource(it) || it.streamUrl.startsWith("https://") }
        if (playableTracks.isEmpty()) return

        val existingController = mediaController
        if ((existingController != null && existingController.mediaItemCount > 0) ||
            _playbackState.value.currentTrack != null
        ) {
            return
        }

        val safeIdx = startIndex.coerceIn(0, playableTracks.lastIndex)
        val activeTrack = playableTracks[safeIdx]
        val clampedPos = positionMs.coerceIn(0L, activeTrack.durationMs.coerceAtLeast(positionMs).coerceAtLeast(0L))

        currentQueue = playableTracks
        activeAlbumTitle = albumTitle ?: activeTrack.album.takeIf { it.isNotBlank() }
        playableTracks.forEach { trackMap[it.id] = it }
        pendingRestore = PendingRestore(
            tracks = playableTracks,
            startIndex = safeIdx,
            positionMs = clampedPos,
            albumTitle = activeAlbumTitle
        )

        _livePositionMs.value = clampedPos
        _playbackState.update { current ->
            current.copy(
                currentTrack = activeTrack,
                activeAlbumTitle = activeAlbumTitle ?: activeTrack.album,
                queue = playableTracks,
                currentIndex = safeIdx,
                isPlaying = false,
                isPlayRequested = false,
                isBuffering = false,
                positionMs = clampedPos,
                durationMs = activeTrack.durationMs,
                isOfflineSource = hasValidLocalFile(activeTrack)
            )
        }
        AuraMusicWidgetProvider.syncState(
            context = context,
            track = activeTrack,
            isPlaying = false,
            positionMs = clampedPos,
            durationMs = activeTrack.durationMs,
            force = true
        )

        if (existingController != null && existingController.mediaItemCount == 0) {
            applyPendingRestoreIfIdle(existingController)
        }
    }

    private fun applyPendingRestoreIfIdle(controller: MediaController) {
        val pending = pendingRestore ?: return
        if (controller.mediaItemCount > 0) {
            pendingRestore = null
            return
        }
        val mediaItems = pending.tracks.map { buildMediaItem(it) }
        val safeIdx = pending.startIndex.coerceIn(0, mediaItems.lastIndex)
        runCatching {
            // Set timeline without calling prepare() while paused so no network/MediaCodec error fires on cold startup.
            controller.setMediaItems(mediaItems, safeIdx, pending.positionMs.coerceAtLeast(0L))
        }
        pendingRestore = null
    }

    private fun ensureRestoredQueueLoaded(controller: MediaController) {
        if (controller.mediaItemCount == 0 && currentQueue.isNotEmpty()) {
            val idx = _playbackState.value.currentIndex.coerceIn(0, currentQueue.lastIndex)
            val savedPos = _playbackState.value.positionMs.coerceAtLeast(0L)
            runCatching {
                controller.setMediaItems(currentQueue.map { buildMediaItem(it) }, idx, savedPos)
            }
            pendingRestore = null
        }
    }

    fun persistCurrentSnapshotNow() {
        persistSnapshotIfReady(force = true)
    }

    private fun persistSnapshotIfReady(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSnapshotPersistMs < 12_000L) return
        val state = _playbackState.value
        val track = state.currentTrack ?: return
        val controllerPos = mediaController?.takeIf { it.mediaItemCount > 0 }?.currentPosition?.coerceAtLeast(0L)
        val posMs = controllerPos ?: _livePositionMs.value.coerceAtLeast(state.positionMs).coerceAtLeast(0L)
        val queue = currentQueue.ifEmpty { listOf(track) }
        lastSnapshotPersistMs = now
        onPlaybackSnapshotChanged(track, queue, posMs, activeAlbumTitle ?: state.activeAlbumTitle)
    }

    fun applyEcoBatteryMode(enabled: Boolean) {
        ecoBatteryMode = enabled
        applyAudioOffload(enabled)
        _playbackState.update { it.copy(ecoAudioOffloadActive = enabled) }
        updatePollingState()
    }

    fun applyAutoNextEnabled(enabled: Boolean) {
        autoNextEnabled = enabled
        _playbackState.update { it.copy(autoNextEnabled = enabled) }
    }

    fun applySoundQualityProfile(profile: SoundQualityProfile) {
        soundQualityProfile = profile
        val activeTrack = _playbackState.value.currentTrack
        val effectiveProfile = if (isLofiVersionTrack(activeTrack)) SoundQualityProfile.LOFI_WARM else profile
        applyAudioOffload(ecoBatteryMode && !isLofiVersionTrack(activeTrack))
        dispatchSoundProfileToService(effectiveProfile, dolbyAtmosEnabled)
        _playbackState.update { it.copy(soundQualityProfile = effectiveProfile) }
    }

    fun applyDolbyAtmosEnabled(enabled: Boolean) {
        dolbyAtmosEnabled = enabled
        val activeTrack = _playbackState.value.currentTrack
        val effectiveProfile = if (isLofiVersionTrack(activeTrack)) SoundQualityProfile.LOFI_WARM else soundQualityProfile
        applyAudioOffload(ecoBatteryMode && !isLofiVersionTrack(activeTrack))
        dispatchSoundProfileToService(effectiveProfile, enabled)
        _playbackState.update { it.copy(dolbyAtmosEnabled = enabled) }
    }

    private fun isLofiVersionTrack(track: TrackEntity?): Boolean {
        return track?.id?.startsWith("lofi_ver_") == true
    }

    private fun currentTrackForController(controller: MediaController): TrackEntity? {
        val id = controller.currentMediaItem?.mediaId
        return id?.let { trackMap[it] }
            ?: currentQueue.getOrNull(controller.currentMediaItemIndex)
            ?: _playbackState.value.currentTrack
    }

    private fun applyTrackAudioProfile(controller: MediaController, track: TrackEntity?) {
        val lofiVersion = isLofiVersionTrack(track)
        val targetParams = if (lofiVersion) {
            // Smooth 0.88x analog tape slowed+pitched varispeed (ratio == 1.0f avoids Media3 Sonic crash)
            PlaybackParameters(0.88f, 0.88f)
        } else {
            buildSafePlaybackParameters(userSelectedSpeed, 1.0f)
        }
        runCatching {
            if (controller.playbackParameters != targetParams) {
                controller.playbackParameters = targetParams
            }
        }
        val targetProfile = if (lofiVersion) SoundQualityProfile.LOFI_WARM else soundQualityProfile
        dispatchSoundProfileToService(targetProfile, dolbyAtmosEnabled)
        applyAudioOffload(ecoBatteryMode && !lofiVersion)
    }

    fun applySmoothFadeEnabled(enabled: Boolean) {
        smoothFadeEnabled = enabled
        _playbackState.update { it.copy(smoothFadeEnabled = enabled) }
    }

    private fun dispatchSoundProfileToService(
        profile: SoundQualityProfile,
        dolbyAtmos: Boolean = dolbyAtmosEnabled
    ) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putString(AuraPlaybackService.ARG_PROFILE_NAME, profile.name)
            putBoolean(AuraPlaybackService.ARG_DOLBY_ATMOS, dolbyAtmos)
        }
        runCatching {
            controller.sendCustomCommand(
                SessionCommand(AuraPlaybackService.COMMAND_SET_SOUND_PROFILE, Bundle.EMPTY),
                args
            )
        }
    }

    private fun applyAudioOffload(enabled: Boolean) {
        val controller = mediaController ?: return
        runCatching {
            val allowOffload = enabled &&
                controller.playbackParameters.speed == 1.0f &&
                soundQualityProfile == SoundQualityProfile.FLAT &&
                !dolbyAtmosEnabled
            val mode = if (allowOffload) {
                TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
            } else {
                TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
            }
            val currentParams = controller.trackSelectionParameters
            val videoDisabled = C.TRACK_TYPE_VIDEO in currentParams.disabledTrackTypes
            if (videoDisabled && currentParams.audioOffloadPreferences.audioOffloadMode == mode) {
                return
            }
            val prefs = TrackSelectionParameters.AudioOffloadPreferences.Builder()
                .setAudioOffloadMode(mode)
                .build()
            controller.trackSelectionParameters = currentParams
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                .setAudioOffloadPreferences(prefs)
                .build()
        }
    }

    private fun fadeInAndPlay(controller: MediaController) {
        volumeFadeJob?.cancel()
        if (!smoothFadeEnabled) {
            controller.volume = 1.0f
            controller.play()
            updatePollingState()
            return
        }
        controller.volume = 0.08f
        controller.play()
        updatePollingState()
        volumeFadeJob = scope.launch {
            val steps = 8
            for (i in 1..steps) {
                val frac = i.toFloat() / steps.toFloat()
                // Smooth quadratic ease-out curve for zero audible pops
                val vol = (0.08f + 0.92f * (1f - (1f - frac) * (1f - frac))).coerceIn(0.08f, 1.0f)
                mediaController?.volume = vol
                delay(22L)
            }
            mediaController?.volume = 1.0f
        }
    }

    private fun fadeOutAndPause(controller: MediaController) {
        volumeFadeJob?.cancel()
        if (!smoothFadeEnabled) {
            controller.pause()
            return
        }
        val startVol = controller.volume.coerceIn(0.15f, 1.0f)
        volumeFadeJob = scope.launch {
            val steps = 6
            for (i in 1..steps) {
                val remain = 1f - (i.toFloat() / steps.toFloat())
                mediaController?.volume = (startVol * remain * remain).coerceAtLeast(0.02f)
                delay(20L)
            }
            mediaController?.pause()
            mediaController?.volume = 1.0f
            syncFromPlayer()
        }
    }

    private fun adaptTrackForNetwork(
        track: TrackEntity,
        forceOnline: Boolean = false,
        forOfflineMode: Boolean = false
    ): TrackEntity {
        if (!forceOnline && hasValidLocalFile(track)) return track
        if (forOfflineMode && !isOnlineProvider()) {
            val cachedUrl = AuraMediaCache.resolveBestCachedStreamUrl(context, track.streamUrl)
            return if (cachedUrl != track.streamUrl) track.copy(streamUrl = cachedUrl) else track
        }
        if (!isWeakNetwork && !forOfflineMode) return track
        val lowUrl = SaavnCatalogApi.toLowBandwidthStreamUrl(track.streamUrl)
        return if (lowUrl != track.streamUrl) track.copy(streamUrl = lowUrl) else track
    }

    fun playQueue(
        tracks: List<TrackEntity>,
        startIndex: Int = 0,
        shuffle: Boolean? = null,
        offlineOnly: Boolean = false,
        onlineOnly: Boolean = false,
        albumTitle: String? = null
    ): Boolean {
        val isDeviceOnline = isOnlineProvider()
        val rawPlayableTracks = when {
            offlineOnly -> {
                if (isDeviceOnline) {
                    tracks.filter { hasPlayableOfflineSource(it) || it.streamUrl.startsWith("https://") }
                } else {
                    tracks.filter { hasPlayableOfflineSource(it) }
                }
            }
            onlineOnly -> tracks.filter { it.streamUrl.startsWith("https://") }
            else -> tracks.filter { hasPlayableOfflineSource(it) || it.streamUrl.startsWith("https://") }
        }

        if (rawPlayableTracks.isEmpty()) {
            val target = tracks.getOrNull(startIndex)
            _playbackState.update {
                it.copy(
                    errorMessage = when {
                        offlineOnly -> if (!isDeviceOnline) {
                            "No offline copy saved for \"${target?.title ?: "this song"}\". Connect online to stream or cache."
                        } else {
                            "Offline Mode active. No playable offline sources found."
                        }
                        onlineOnly -> "Online Mode active. This song has no online stream URL — switch to Hybrid or Offline mode."
                        else -> "No playable audio sources found."
                    }
                )
            }
            return false
        }

        val playableTracks = rawPlayableTracks.map {
            adaptTrackForNetwork(it, forceOnline = onlineOnly, forOfflineMode = offlineOnly)
        }
        val targetTrack = tracks.getOrNull(startIndex)
        val existingController = mediaController
        // If user tapped the currently active track (and isn't triggering Shuffle), toggle Play/Pause instead of restarting
        if (shuffle == null && targetTrack != null && existingController != null &&
            existingController.currentMediaItem?.mediaId == targetTrack.id
        ) {
            togglePlayPause()
            return true
        }

        val resolvedIndex = targetTrack?.let { target ->
            playableTracks.indexOfFirst { it.id == target.id }.takeIf { it >= 0 }
        } ?: 0

        pendingRestore = null
        consecutiveErrorSkips = 0
        codecRecoveryAttempts = 0
        codecRecoveryJob?.cancel()
        lowBitrateFallbackAttempted.clear()
        activeForceOnlineStream = onlineOnly
        currentQueue = playableTracks
        activeAlbumTitle = albumTitle ?: targetTrack?.album?.takeIf { it.isNotBlank() }
        playableTracks.forEach { trackMap[it.id] = it }
        playableTracks.getOrNull(resolvedIndex)?.let { firstTrack ->
            lastRecordedPlayedId = firstTrack.id
            onTrackStarted(firstTrack)
        }

        val mediaItems = playableTracks.map { buildMediaItem(it, activeAlbumTitle, forceOnline = onlineOnly) }
        if (existingController == null) {
            connect()
            scope.launch {
                repeat(20) {
                    if (mediaController != null) return@repeat
                    delay(100)
                }
                mediaController?.let { ready ->
                    ready.setMediaItems(mediaItems, resolvedIndex, 0L)
                    shuffle?.let { ready.shuffleModeEnabled = it }
                    applyTrackAudioProfile(ready, playableTracks.getOrNull(resolvedIndex))
                    ready.prepare()
                    fadeInAndPlay(ready)
                    syncFromPlayer()
                    persistSnapshotIfReady(force = true)
                }
            }
            return true
        }

        existingController.setMediaItems(mediaItems, resolvedIndex, 0L)
        shuffle?.let { existingController.shuffleModeEnabled = it }
        applyTrackAudioProfile(existingController, playableTracks.getOrNull(resolvedIndex))
        existingController.prepare()
        fadeInAndPlay(existingController)
        _playbackState.update { it.copy(errorMessage = null) }
        syncFromPlayer()
        persistSnapshotIfReady(force = true)
        return true
    }

    fun updateTrackMetadataInQueue(updated: TrackEntity) {
        trackMap[updated.id] = updated
        currentQueue = currentQueue.map { if (it.id == updated.id) updated else it }
        _playbackState.update { state ->
            state.copy(
                currentTrack = if (state.currentTrack?.id == updated.id) updated else state.currentTrack,
                queue = currentQueue
            )
        }
    }

    /**
     * Appends extra same-category tracks seamlessly to the live ExoPlayer queue without
     * restarting or interrupting the currently playing song.
     */
    fun appendTracksToQueue(
        extraTracks: List<TrackEntity>,
        expectedCurrentTrackId: String
    ) {
        if (extraTracks.isEmpty()) return
        val controller = mediaController ?: return
        val activeId = controller.currentMediaItem?.mediaId ?: currentQueue.firstOrNull()?.id
        if (activeId != expectedCurrentTrackId) return

        val existingIds = currentQueue.map { it.id }.toSet()
        val rawPlayableNew = extraTracks.filter { track ->
            track.id !in existingIds &&
                if (activeForceOnlineStream) track.streamUrl.startsWith("https://")
                else (hasValidLocalFile(track) || track.streamUrl.startsWith("https://"))
        }
        if (rawPlayableNew.isEmpty()) return

        val playableNew = rawPlayableNew.map { adaptTrackForNetwork(it, forceOnline = activeForceOnlineStream) }
        playableNew.forEach { trackMap[it.id] = it }
        currentQueue = currentQueue + playableNew
        controller.addMediaItems(playableNew.map { buildMediaItem(it, activeAlbumTitle, forceOnline = activeForceOnlineStream) })
        _playbackState.update { state ->
            state.copy(queue = currentQueue)
        }
    }

    fun togglePlayPause() {
        val controller = mediaController
        if (controller == null) {
            if (currentQueue.isNotEmpty()) {
                connect()
                scope.launch {
                    repeat(20) {
                        if (mediaController != null) return@repeat
                        delay(100)
                    }
                    mediaController?.let { ready ->
                        if (ready.mediaItemCount == 0 && currentQueue.isNotEmpty()) {
                            val idx = _playbackState.value.currentIndex.coerceIn(0, currentQueue.lastIndex)
                            val savedPos = _playbackState.value.positionMs.coerceAtLeast(0L)
                            ready.setMediaItems(currentQueue.map { buildMediaItem(it) }, idx, savedPos)
                            applyTrackAudioProfile(ready, currentQueue.getOrNull(idx))
                            ready.prepare()
                            pendingRestore = null
                        } else {
                            applyTrackAudioProfile(ready, currentTrackForController(ready))
                        }
                        fadeInAndPlay(ready)
                        syncFromPlayer()
                        persistSnapshotIfReady(force = true)
                    }
                }
            }
            return
        }

        if (controller.mediaItemCount == 0 && currentQueue.isNotEmpty()) {
            val idx = _playbackState.value.currentIndex.coerceIn(0, currentQueue.lastIndex)
            val savedPos = _playbackState.value.positionMs.coerceAtLeast(0L)
            controller.setMediaItems(currentQueue.map { buildMediaItem(it) }, idx, savedPos)
            applyTrackAudioProfile(controller, currentQueue.getOrNull(idx))
            controller.prepare()
            pendingRestore = null
            fadeInAndPlay(controller)
            syncFromPlayer()
            persistSnapshotIfReady(force = true)
            return
        }

        val currentlyPlayingOrStarting =
            controller.isPlaying || (controller.playWhenReady && controller.playbackState == Player.STATE_BUFFERING)
        if (currentlyPlayingOrStarting) {
            fadeOutAndPause(controller)
        } else {
            applyTrackAudioProfile(controller, currentTrackForController(controller))
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            } else if (controller.playbackState == Player.STATE_IDLE && currentQueue.isNotEmpty()) {
                controller.prepare()
            }
            fadeInAndPlay(controller)
        }
        syncFromPlayer()
        persistSnapshotIfReady(force = true)
    }

    fun skipToNext() {
        val controller = mediaController ?: return
        ensureRestoredQueueLoaded(controller)
        consecutiveErrorSkips = 0
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(0, 0L)
        }
        controller.prepare()
        controller.play()
        syncFromPlayer()
        persistSnapshotIfReady(force = true)
    }

    fun skipToPrevious() {
        val controller = mediaController ?: return
        ensureRestoredQueueLoaded(controller)
        if (controller.currentPosition > 4_000L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
        controller.prepare()
        controller.play()
        syncFromPlayer()
        persistSnapshotIfReady(force = true)
    }

    fun seekToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        ensureRestoredQueueLoaded(controller)
        if (index in 0 until controller.mediaItemCount) {
            controller.seekTo(index, 0L)
            controller.prepare()
            controller.play()
            syncFromPlayer()
            persistSnapshotIfReady(force = true)
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        ensureRestoredQueueLoaded(controller)
        val safePos = positionMs.coerceAtLeast(0L)
        controller.seekTo(safePos)
        _livePositionMs.value = safePos
        _playbackState.update { it.copy(positionMs = safePos) }
        persistSnapshotIfReady(force = true)
    }

    fun toggleShuffle(): Boolean {
        val controller = mediaController ?: return false
        val next = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = next
        syncFromPlayer()
        return next
    }

    fun setShuffleEnabled(enabled: Boolean) {
        mediaController?.let { controller ->
            controller.shuffleModeEnabled = enabled
            syncFromPlayer()
        } ?: _playbackState.update { it.copy(shuffleEnabled = enabled) }
    }

    fun cycleRepeatMode(): RepeatModeState {
        val controller = mediaController ?: return RepeatModeState.OFF
        val nextPlayerMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = nextPlayerMode
        syncFromPlayer()
        return mapRepeatMode(nextPlayerMode)
    }

    fun setRepeatMode(mode: RepeatModeState) {
        val playerMode = when (mode) {
            RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
            RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        }
        mediaController?.let { controller ->
            controller.repeatMode = playerMode
            syncFromPlayer()
        } ?: _playbackState.update { it.copy(repeatMode = mode) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        userSelectedSpeed = clamped
        val controller = mediaController ?: return
        controller.playbackParameters = buildSafePlaybackParameters(clamped, 1.0f)
        applyAudioOffload(ecoBatteryMode)
        syncFromPlayer()
    }

    /**
     * Prevents Media3 1.5.x Sonic.insertPitchPeriod ArrayIndexOutOfBoundsException
     * when (speed / pitch) falls into the narrow (0.85, 1.0) underflow window.
     */
    private fun buildSafePlaybackParameters(speed: Float, pitch: Float): PlaybackParameters {
        val s = speed.coerceIn(0.5f, 2.0f)
        val p = pitch.coerceIn(0.5f, 2.0f)
        val ratio = s / p
        return if (ratio in 0.85f..0.9999f) {
            // Use clean varispeed (ratio == 1.0f) so Sonic bypasses insertPitchPeriod completely
            PlaybackParameters(s, s)
        } else {
            PlaybackParameters(s, p)
        }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            mediaController?.volume = 1.0f
            _playbackState.update { it.copy(sleepTimerRemainingMs = 0L) }
            return
        }

        val endTimeMs = System.currentTimeMillis() + minutes * 60_000L
        _playbackState.update { it.copy(sleepTimerRemainingMs = minutes * 60_000L) }

        sleepTimerJob = scope.launch {
            while (isActive) {
                val remaining = (endTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _playbackState.update { it.copy(sleepTimerRemainingMs = remaining) }
                if (remaining in 1L..5_000L) {
                    // Gentle fade-out in final 5 seconds before pausing to preserve battery
                    mediaController?.volume = (remaining / 5_000f).coerceIn(0.05f, 1.0f)
                }
                if (remaining == 0L) {
                    mediaController?.pause()
                    mediaController?.volume = 1.0f
                    break
                }
                delay(1_000L)
            }
        }
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    fun release() {
        positionPollJob?.cancel()
        sleepTimerJob?.cancel()
        volumeFadeJob?.cancel()
        codecRecoveryJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        scope.cancel()
    }

    private fun isCodecResourceReclaimedError(error: PlaybackException): Boolean {
        if (error.errorCode == PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED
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

    private fun buildMediaItem(track: TrackEntity): MediaItem =
        buildMediaItem(track, activeAlbumTitle)

    private fun reconstructTrackFromMediaItem(item: MediaItem): TrackEntity? =
        Companion.reconstructTrackFromMediaItem(item)

    private fun isLocalUriString(value: String): Boolean {
        return value.startsWith("content://") ||
            value.startsWith("file://") ||
            value.startsWith("android.resource://")
    }

    private fun hasValidLocalFile(track: TrackEntity): Boolean {
        val path = track.localFilePath
        if (!path.isNullOrBlank()) {
            if (isLocalUriString(path)) return true
            val file = File(path.removePrefix("file://"))
            if (file.exists() && file.length() > 0L) return true
        }
        return isLocalUriString(track.streamUrl)
    }

    private fun hasPlayableOfflineSource(track: TrackEntity): Boolean =
        hasValidLocalFile(track) || AuraMediaCache.isTrackCachedOnDisk(context, track)

    private fun syncFromPlayer() {
        val controller = mediaController ?: return
        val itemCount = controller.mediaItemCount

        // If the OS removed the Activity from Recent Apps while AuraPlaybackService kept playing,
        // rebuild trackMap and currentQueue directly from the live MediaController timeline.
        if (itemCount > 0) {
            val currentMediaId = controller.currentMediaItem?.mediaId
            val needsRebuild = currentQueue.size != itemCount ||
                (currentMediaId != null && trackMap[currentMediaId] == null)
            if (needsRebuild) {
                val rebuilt = mutableListOf<TrackEntity>()
                for (i in 0 until itemCount) {
                    val item = controller.getMediaItemAt(i)
                    val existing = trackMap[item.mediaId]
                    val resolved = existing ?: reconstructTrackFromMediaItem(item)
                    if (resolved != null) {
                        trackMap[resolved.id] = resolved
                        rebuilt.add(resolved)
                    }
                }
                if (rebuilt.isNotEmpty()) {
                    currentQueue = rebuilt
                }
                if (activeAlbumTitle == null) {
                    activeAlbumTitle = controller.currentMediaItem?.mediaMetadata?.extras
                        ?.getString(EXTRA_QUEUE_ALBUM_TITLE)
                }
            }
        } else if (pendingRestore != null) {
            // Keep restored track visible on Home screen until MediaController accepts items
            return
        }

        val mediaId = controller.currentMediaItem?.mediaId
        val activeTrack = mediaId?.let { trackMap[it] } ?: currentQueue.getOrNull(controller.currentMediaItemIndex)
        val rawPlayerDuration = controller.duration
        val playerDuration = if (rawPlayerDuration > 1_000L) rawPlayerDuration else activeTrack?.durationMs ?: 0L

        // Sync exact container audio duration whenever ExoPlayer resolves the actual track length
        if (activeTrack != null && rawPlayerDuration > 1_000L && kotlin.math.abs(rawPlayerDuration - activeTrack.durationMs) > 1_500L) {
            val updated = activeTrack.copy(durationMs = rawPlayerDuration)
            trackMap[updated.id] = updated
            currentQueue = currentQueue.map { if (it.id == updated.id) updated else it }
            onActualDurationResolved(updated.id, rawPlayerDuration)
        }

        val resolvedTrack = activeTrack?.let { trackMap[it.id] ?: it }
        val isOffline = resolvedTrack?.let { hasValidLocalFile(it) } ?: false
        val controllerPos = controller.currentPosition.coerceAtLeast(0L)
        val isIdleRestored = controller.playbackState == Player.STATE_IDLE && !controller.playWhenReady

        val resolvedPos = if (isIdleRestored && controllerPos == 0L &&
            _playbackState.value.currentTrack?.id == resolvedTrack?.id && _playbackState.value.positionMs > 0L
        ) {
            _playbackState.value.positionMs
        } else {
            controllerPos
        }
        _livePositionMs.value = resolvedPos

        _playbackState.update { current ->
            current.copy(
                currentTrack = resolvedTrack,
                activeAlbumTitle = activeAlbumTitle ?: resolvedTrack?.album,
                queue = currentQueue,
                currentIndex = controller.currentMediaItemIndex,
                isPlaying = controller.isPlaying,
                isPlayRequested = controller.playWhenReady,
                isBuffering = controller.playbackState == Player.STATE_BUFFERING,
                positionMs = resolvedPos,
                durationMs = playerDuration,
                shuffleEnabled = controller.shuffleModeEnabled,
                autoNextEnabled = autoNextEnabled,
                repeatMode = mapRepeatMode(controller.repeatMode),
                playbackSpeed = controller.playbackParameters.speed,
                isOfflineSource = isOffline,
                ecoAudioOffloadActive = ecoBatteryMode &&
                    controller.playbackParameters.speed == 1.0f &&
                    soundQualityProfile == SoundQualityProfile.FLAT &&
                    !dolbyAtmosEnabled,
                soundQualityProfile = if (isLofiVersionTrack(resolvedTrack)) {
                    SoundQualityProfile.LOFI_WARM
                } else {
                    soundQualityProfile
                },
                dolbyAtmosEnabled = dolbyAtmosEnabled,
                audioSessionId = controller.sessionExtras
                    .getInt(AuraPlaybackService.EXTRA_AUDIO_SESSION_ID, current.audioSessionId),
                smoothFadeEnabled = smoothFadeEnabled
            )
        }
        val stateSnapshot = _playbackState.value
        AuraMusicWidgetProvider.syncState(
            context = context,
            track = stateSnapshot.currentTrack,
            isPlaying = stateSnapshot.isPlaying || (stateSnapshot.isPlayRequested && stateSnapshot.isBuffering),
            positionMs = resolvedPos,
            durationMs = stateSnapshot.durationMs,
            force = false
        )
    }

    private fun updatePollingState() {
        val controller = mediaController
        val isActivePlayback = controller != null && (controller.isPlaying || (controller.playWhenReady && controller.playbackState == Player.STATE_READY))
        val shouldPoll = isForegroundUiActive && isActivePlayback
        if (shouldPoll && positionPollJob?.isActive != true) {
            positionPollJob = scope.launch {
                while (isActive) {
                    val c = mediaController ?: break
                    val playingNow = c.isPlaying || (c.playWhenReady && c.playbackState == Player.STATE_READY)
                    if (!playingNow || !isForegroundUiActive) break
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    if (_livePositionMs.value != pos) {
                        _livePositionMs.value = pos
                    }
                    val rawDur = c.duration
                    val dur = rawDur.takeIf { it > 1_000L }
                        ?: _playbackState.value.currentTrack?.durationMs
                        ?: 0L
                    if (dur > 0L && _playbackState.value.durationMs != dur) {
                        _playbackState.update { it.copy(durationMs = dur) }
                    }
                    persistSnapshotIfReady(force = false)
                    delay(if (ecoBatteryMode) 800L else 500L)
                }
            }
        } else if (!shouldPoll) {
            positionPollJob?.cancel()
            positionPollJob = null
        }
    }

    private fun mapRepeatMode(playerMode: Int): RepeatModeState = when (playerMode) {
        Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
        Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
        else -> RepeatModeState.OFF
    }

    companion object {
        private const val EXTRA_STREAM_URL = "aura_extra_stream_url"
        private const val EXTRA_ARTWORK_URL = "aura_extra_artwork_url"
        private const val EXTRA_LOCAL_ARTWORK_KEY = "aura_extra_local_artwork_key"
        private const val EXTRA_LOCAL_FILE_PATH = "aura_extra_local_file_path"
        private const val EXTRA_GENRE = "aura_extra_genre"
        private const val EXTRA_DURATION_MS = "aura_extra_duration_ms"
        private const val EXTRA_SOURCE_TYPE = "aura_extra_source_type"
        private const val EXTRA_IS_FAVORITE = "aura_extra_is_favorite"
        private const val EXTRA_QUEUE_ALBUM_TITLE = "aura_extra_queue_album_title"

        fun buildMediaItem(
            track: TrackEntity,
            albumTitle: String? = null,
            forceOnline: Boolean = false
        ): MediaItem {
            val localFile = track.localFilePath?.let { File(it) }
            val isLocal = !forceOnline && localFile != null && localFile.exists() && localFile.length() > 0L
            val uri = if (isLocal) {
                Uri.fromFile(localFile)
            } else {
                Uri.parse(track.streamUrl)
            }
            val extras = Bundle().apply {
                putString(EXTRA_STREAM_URL, track.streamUrl)
                putString(EXTRA_ARTWORK_URL, track.artworkUrl)
                putString(EXTRA_LOCAL_ARTWORK_KEY, track.localArtworkKey)
                track.localFilePath?.let { putString(EXTRA_LOCAL_FILE_PATH, it) }
                putString(EXTRA_GENRE, track.genre)
                putLong(EXTRA_DURATION_MS, track.durationMs)
                putString(EXTRA_SOURCE_TYPE, track.sourceType)
                putBoolean(EXTRA_IS_FAVORITE, track.isFavorite)
                albumTitle?.let { putString(EXTRA_QUEUE_ALBUM_TITLE, it) }
            }
            val metadataBuilder = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .setGenre(track.genre)
                .setExtras(extras)
            if (track.artworkUrl.startsWith("https://")) {
                metadataBuilder.setArtworkUri(Uri.parse(track.artworkUrl))
            }
            return MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(uri)
                .setMediaMetadata(metadataBuilder.build())
                .build()
        }

        fun reconstructTrackFromMediaItem(item: MediaItem): TrackEntity? {
            val id = item.mediaId.takeIf { it.isNotBlank() } ?: return null
            val meta = item.mediaMetadata
            val extras = meta.extras
            val localUri = item.localConfiguration?.uri?.toString().orEmpty()
            val streamUrl = extras?.getString(EXTRA_STREAM_URL)?.takeIf { it.isNotBlank() }
                ?: if (localUri.startsWith("https://")) localUri else ""
            val localFilePath = extras?.getString(EXTRA_LOCAL_FILE_PATH)?.takeIf { it.isNotBlank() }
                ?: if (localUri.startsWith("file://")) Uri.parse(localUri).path else null
            val artworkUrl = extras?.getString(EXTRA_ARTWORK_URL)?.takeIf { it.isNotBlank() }
                ?: meta.artworkUri?.toString().orEmpty()
            val durationMs = extras?.getLong(EXTRA_DURATION_MS, 0L)?.takeIf { it > 0L } ?: 180_000L
            return TrackEntity(
                id = id,
                title = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: "AuraPlay Track",
                artist = meta.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                album = meta.albumTitle?.toString()?.takeIf { it.isNotBlank() } ?: "AuraPlay",
                genre = extras?.getString(EXTRA_GENRE) ?: meta.genre?.toString().orEmpty(),
                durationMs = durationMs,
                streamUrl = streamUrl,
                artworkUrl = artworkUrl,
                localArtworkKey = extras?.getString(EXTRA_LOCAL_ARTWORK_KEY)?.takeIf { it.isNotBlank() } ?: "aurora",
                localFilePath = localFilePath,
                isFavorite = extras?.getBoolean(EXTRA_IS_FAVORITE, false) ?: false,
                sourceType = extras?.getString(EXTRA_SOURCE_TYPE)?.takeIf { it.isNotBlank() } ?: TrackSourceType.CATALOG
            )
        }
    }
}
