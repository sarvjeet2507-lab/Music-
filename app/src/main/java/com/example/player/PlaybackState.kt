package com.example.player

import com.example.data.local.TrackEntity

enum class RepeatModeState {
    OFF,
    ALL,
    ONE
}

data class PlaybackState(
    val currentTrack: TrackEntity? = null,
    val activeAlbumTitle: String? = null,
    val queue: List<TrackEntity> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isPlayRequested: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val autoNextEnabled: Boolean = true,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val playbackSpeed: Float = 1.0f,
    val isOfflineSource: Boolean = false,
    val ecoAudioOffloadActive: Boolean = true,
    val soundQualityProfile: SoundQualityProfile = SoundQualityProfile.ULTRA_HD,
    val dolbyAtmosEnabled: Boolean = false,
    val audioSessionId: Int = 0,
    val smoothFadeEnabled: Boolean = true,
    val sleepTimerRemainingMs: Long = 0L,
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val trackRemainingMs: Long
        get() = (durationMs - positionMs).coerceAtLeast(0L)

    val showPauseButton: Boolean
        get() = isPlaying || (isPlayRequested && isBuffering)

    /**
     * Exact total duration across every track in the active album/queue,
     * incorporating the live container-resolved duration for the current song.
     */
    val albumTotalDurationMs: Long
        get() {
            if (queue.isEmpty()) return durationMs
            return queue.foldIndexed(0L) { index, acc, track ->
                val trackDur = if (index == currentIndex && durationMs > 1_000L) {
                    durationMs
                } else {
                    track.durationMs.coerceAtLeast(0L)
                }
                acc + trackDur
            }
        }

    /**
     * Live cumulative elapsed time within the active album/queue.
     */
    val albumElapsedMs: Long
        get() {
            if (queue.isEmpty() || currentIndex < 0) return positionMs
            var elapsedBefore = 0L
            for (i in 0 until currentIndex.coerceAtMost(queue.size)) {
                elapsedBefore += queue[i].durationMs.coerceAtLeast(0L)
            }
            return (elapsedBefore + positionMs).coerceAtMost(albumTotalDurationMs.coerceAtLeast(positionMs))
        }

    val albumRemainingMs: Long
        get() = (albumTotalDurationMs - albumElapsedMs).coerceAtLeast(0L)

    val albumProgressFraction: Float
        get() {
            val total = albumTotalDurationMs
            return if (total > 0L) (albumElapsedMs.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
        }

    val resolvedAlbumLabel: String
        get() = activeAlbumTitle?.takeIf { it.isNotBlank() }
            ?: currentTrack?.album?.takeIf { it.isNotBlank() }
            ?: "Now Playing Queue"
}
