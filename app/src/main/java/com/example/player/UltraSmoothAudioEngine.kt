package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer

enum class SoundQualityProfile(
    val label: String,
    val shortBadge: String,
    val description: String
) {
    ULTRA_SMOOTH(
        label = "Ultra Smooth",
        shortBadge = "ULTRA SMOOTH",
        description = "Silky treble, lush warm vocals & zero harshness"
    ),
    LOFI_WARM(
        label = "Lo-Fi Warm",
        shortBadge = "LO-FI WARM",
        description = "Cozy analog warmth, mellow highs & pillowy low end"
    ),
    STUDIO_CLEAR(
        label = "Studio Clear",
        shortBadge = "STUDIO HD",
        description = "Balanced studio staging & crisp vocal presence"
    ),
    DEEP_BASS(
        label = "Deep Bass",
        shortBadge = "DEEP BASS",
        description = "Rich sub-bass punch with smooth top-end control"
    ),
    FLAT(
        label = "Pure Flat",
        shortBadge = "PURE FLAT",
        description = "Direct untouched audio output"
    )
}

/**
 * Hardware-accelerated Android DSP mastering engine attached to ExoPlayer's active audio session.
 * Shapes multi-band EQ by real band center frequencies, smooth sub-bass warmth, and gentle
 * loudness headroom without clipping or audio artifacts.
 */
class UltraSmoothAudioEngine {

    private var attachedSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentProfile: SoundQualityProfile = SoundQualityProfile.ULTRA_SMOOTH

    fun attachToSession(audioSessionId: Int, profile: SoundQualityProfile = currentProfile) {
        currentProfile = profile
        if (audioSessionId <= 0) return
        if (attachedSessionId != audioSessionId) {
            release()
            attachedSessionId = audioSessionId
            runCatching {
                equalizer = Equalizer(0, audioSessionId)
            }
            runCatching {
                bassBoost = BassBoost(0, audioSessionId)
            }
            runCatching {
                loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            }
        }
        applyProfile(profile)
    }

    fun applyProfile(profile: SoundQualityProfile) {
        currentProfile = profile
        val isFlat = profile == SoundQualityProfile.FLAT

        runCatching {
            equalizer?.let { eq ->
                eq.enabled = !isFlat
                if (!isFlat) {
                    val bands = eq.numberOfBands.toInt()
                    val range = eq.bandLevelRange
                    val minMb = range.getOrNull(0)?.toInt() ?: -1500
                    val maxMb = range.getOrNull(1)?.toInt() ?: 1500
                    for (band in 0 until bands) {
                        val b = band.toShort()
                        val centerHz = eq.getCenterFreq(b) / 1000 // milliHertz -> Hz
                        val targetMb = targetGainMilliBels(profile, centerHz)
                            .coerceIn(minMb, maxMb)
                        eq.setBandLevel(b, targetMb.toShort())
                    }
                }
            }
        }

        runCatching {
            bassBoost?.let { bb ->
                val strength: Short = when (profile) {
                    SoundQualityProfile.ULTRA_SMOOTH -> 220
                    SoundQualityProfile.LOFI_WARM -> 340
                    SoundQualityProfile.STUDIO_CLEAR -> 130
                    SoundQualityProfile.DEEP_BASS -> 650
                    SoundQualityProfile.FLAT -> 0
                }
                bb.enabled = strength > 0
                if (bb.strengthSupported && strength > 0) {
                    bb.setStrength(strength)
                }
            }
        }

        runCatching {
            loudnessEnhancer?.let { le ->
                val gainMb = when (profile) {
                    SoundQualityProfile.ULTRA_SMOOTH -> 180
                    SoundQualityProfile.LOFI_WARM -> 140
                    SoundQualityProfile.STUDIO_CLEAR -> 220
                    SoundQualityProfile.DEEP_BASS -> 120
                    SoundQualityProfile.FLAT -> 0
                }
                le.enabled = gainMb > 0
                if (gainMb > 0) {
                    le.setTargetGain(gainMb)
                }
            }
        }
    }

    /**
     * Smooth acoustic mastering curve in millibels (100 mB = 1 dB) keyed by band center frequency.
     * Deliberately softens harsh 3-6 kHz sibilance and adds silky air/warmth for fatigue-free listening.
     */
    private fun targetGainMilliBels(profile: SoundQualityProfile, centerHz: Int): Int {
        return when (profile) {
            SoundQualityProfile.ULTRA_SMOOTH -> when {
                centerHz <= 90 -> 240      // +2.4 dB silky sub-bass foundation
                centerHz <= 320 -> 150     // +1.5 dB lush body warmth
                centerHz <= 1200 -> 110    // +1.1 dB smooth intimate vocals
                centerHz <= 4500 -> -80    // -0.8 dB gentle de-harshing on sibilance
                else -> 190                // +1.9 dB airy crystal shimmer
            }

            SoundQualityProfile.LOFI_WARM -> when {
                centerHz <= 90 -> 300      // +3.0 dB cozy warm low-end
                centerHz <= 320 -> 260     // +2.6 dB analog tape warmth
                centerHz <= 1200 -> 60     // +0.6 dB relaxed vocal core
                centerHz <= 4500 -> -220   // -2.2 dB mellow softened highs
                else -> -360               // -3.6 dB classic warm lo-fi roll-off
            }

            SoundQualityProfile.STUDIO_CLEAR -> when {
                centerHz <= 90 -> 120
                centerHz <= 320 -> 60
                centerHz <= 1200 -> 180
                centerHz <= 4500 -> 240
                else -> 260
            }

            SoundQualityProfile.DEEP_BASS -> when {
                centerHz <= 90 -> 520
                centerHz <= 320 -> 340
                centerHz <= 1200 -> 40
                centerHz <= 4500 -> -40
                else -> 140
            }

            SoundQualityProfile.FLAT -> 0
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        attachedSessionId = 0
    }
}
