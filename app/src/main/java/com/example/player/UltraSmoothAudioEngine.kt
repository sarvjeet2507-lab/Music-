package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build

enum class SoundQualityProfile(
    val label: String,
    val shortBadge: String,
    val description: String
) {
    DOLBY_ATMOS_VISION_8K(
        label = "Dolby Atmos Vision 8K (32-bit / 64-bit)",
        shortBadge = "8K DOLBY ATMOS",
        description = "Master-grade 32-bit/64-bit 8K spatial audio with extreme clarity & cinematic height"
    ),
    DOLBY_ATMOS_VISION_4K(
        label = "Dolby Atmos Vision 4K (Hi-Res Studio)",
        shortBadge = "4K DOLBY ATMOS",
        description = "High-definition 4K spatial mastering with rich surround staging"
    ),
    ULTRA_HD(
        label = "Ultra HD 32-bit",
        shortBadge = "ULTRA HD",
        description = "32-bit Hi-Res clarity, wide studio headroom & crystal detail"
    ),
    DOLBY_ATMOS(
        label = "Dolby Atmos",
        shortBadge = "DOLBY ATMOS",
        description = "Universal 3D spatial surround dome & cinematic vocals"
    ),
    ULTRA_SMOOTH(
        label = "Ultra Smooth",
        shortBadge = "ULTRA SMOOTH",
        description = "Silky treble, lush warm vocals & zero harshness"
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
    LOFI_WARM(
        label = "Lo-Fi Warm",
        shortBadge = "LO-FI WARM",
        description = "Cozy analog warmth, mellow highs & pillowy low end"
    ),
    FLAT(
        label = "Pure Flat",
        shortBadge = "PURE FLAT",
        description = "Direct untouched audio output"
    )
}

/**
 * Universal Android DSP mastering engine (Equalizer + BassBoost + 3D Virtualizer +
 * LoudnessEnhancer + API 28+ DynamicsProcessing) engineered to deliver Ultra HD clarity and
 * Dolby Atmos-style 3D spatial surround across ALL Android phones.
 */
class UltraSmoothAudioEngine {

    private var attachedSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var currentProfile: SoundQualityProfile = SoundQualityProfile.ULTRA_HD
    private var currentDolbyAtmos: Boolean = false

    fun attachToSession(
        audioSessionId: Int,
        profile: SoundQualityProfile = currentProfile,
        dolbyAtmos: Boolean = currentDolbyAtmos
    ) {
        currentProfile = profile
        currentDolbyAtmos = dolbyAtmos
        if (audioSessionId <= 0) return
        if (attachedSessionId != audioSessionId) {
            release()
            attachedSessionId = audioSessionId
            runCatching { equalizer = Equalizer(0, audioSessionId) }
            runCatching { bassBoost = BassBoost(0, audioSessionId) }
            runCatching { virtualizer = Virtualizer(0, audioSessionId) }
            runCatching { loudnessEnhancer = LoudnessEnhancer(audioSessionId) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching {
                    val config = DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                        2,
                        true,
                        4,
                        true,
                        4,
                        true,
                        4,
                        true
                    ).build()
                    dynamicsProcessing = DynamicsProcessing(0, audioSessionId, config)
                }
            }
        }
        applyProfile(profile, dolbyAtmos)
    }

    fun applyProfile(
        profile: SoundQualityProfile,
        dolbyAtmos: Boolean = currentDolbyAtmos
    ) {
        currentProfile = profile
        currentDolbyAtmos = dolbyAtmos
        val atmosActive = dolbyAtmos || profile == SoundQualityProfile.DOLBY_ATMOS
        val isFlat = profile == SoundQualityProfile.FLAT && !atmosActive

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
                        val baseMb = targetGainMilliBels(profile, centerHz)
                        val atmosLiftMb = if (dolbyAtmos && profile != SoundQualityProfile.DOLBY_ATMOS) {
                            when {
                                centerHz <= 90 -> 90
                                centerHz <= 1500 -> 60
                                else -> 110
                            }
                        } else {
                            0
                        }
                        val targetMb = (baseMb + atmosLiftMb).coerceIn(minMb, maxMb)
                        eq.setBandLevel(b, targetMb.toShort())
                    }
                }
            }
        }

        runCatching {
            bassBoost?.let { bb ->
                val baseStrength: Short = when (profile) {
                    SoundQualityProfile.DOLBY_ATMOS_VISION_8K -> 420
                    SoundQualityProfile.DOLBY_ATMOS_VISION_4K -> 360
                    SoundQualityProfile.ULTRA_HD -> 200
                    SoundQualityProfile.DOLBY_ATMOS -> 320
                    SoundQualityProfile.ULTRA_SMOOTH -> 220
                    SoundQualityProfile.LOFI_WARM -> 340
                    SoundQualityProfile.STUDIO_CLEAR -> 130
                    SoundQualityProfile.DEEP_BASS -> 650
                    SoundQualityProfile.FLAT -> 0
                }
                val finalStrength = if (atmosActive && baseStrength < 280) 280.toShort() else baseStrength
                bb.enabled = finalStrength > 0
                if (bb.strengthSupported && finalStrength > 0) {
                    bb.setStrength(finalStrength)
                }
            }
        }

        runCatching {
            virtualizer?.let { virt ->
                val spatialStrength: Short = when {
                    profile == SoundQualityProfile.DOLBY_ATMOS_VISION_8K -> 1000
                    profile == SoundQualityProfile.DOLBY_ATMOS_VISION_4K -> 950
                    atmosActive -> 920
                    profile == SoundQualityProfile.ULTRA_HD -> 360
                    profile == SoundQualityProfile.STUDIO_CLEAR -> 240
                    profile == SoundQualityProfile.ULTRA_SMOOTH -> 180
                    else -> 0
                }
                virt.enabled = spatialStrength > 0
                if (virt.strengthSupported && spatialStrength > 0) {
                    virt.setStrength(spatialStrength)
                }
            }
        }

        runCatching {
            loudnessEnhancer?.let { le ->
                val gainMb = when {
                    profile == SoundQualityProfile.DOLBY_ATMOS_VISION_8K -> 340
                    profile == SoundQualityProfile.DOLBY_ATMOS_VISION_4K -> 300
                    profile == SoundQualityProfile.ULTRA_HD && atmosActive -> 280
                    profile == SoundQualityProfile.ULTRA_HD -> 260
                    atmosActive -> 240
                    profile == SoundQualityProfile.ULTRA_SMOOTH -> 180
                    profile == SoundQualityProfile.LOFI_WARM -> 140
                    profile == SoundQualityProfile.STUDIO_CLEAR -> 220
                    profile == SoundQualityProfile.DEEP_BASS -> 120
                    else -> 0
                }
                le.enabled = gainMb > 0
                if (gainMb > 0) {
                    le.setTargetGain(gainMb)
                }
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                dynamicsProcessing?.let { dp ->
                    val useLimiter = !isFlat
                    dp.enabled = useLimiter
                    if (useLimiter) {
                        val inputGainDb = when {
                            profile == SoundQualityProfile.DOLBY_ATMOS_VISION_8K -> 2.6f
                            profile == SoundQualityProfile.DOLBY_ATMOS_VISION_4K -> 2.4f
                            atmosActive -> 2.2f
                            profile == SoundQualityProfile.ULTRA_HD -> 1.8f
                            else -> 0.8f
                        }
                        dp.setInputGainAllChannelsTo(inputGainDb)
                    }
                }
            }
        }
    }

    /**
     * Smooth acoustic mastering curve in millibels (100 mB = 1 dB) keyed by band center frequency.
     */
    private fun targetGainMilliBels(profile: SoundQualityProfile, centerHz: Int): Int {
        return when (profile) {
            SoundQualityProfile.DOLBY_ATMOS_VISION_8K -> when {
                centerHz <= 90 -> 380      // +3.8 dB 8K master sub extension
                centerHz <= 320 -> 210     // +2.1 dB 32-bit / 64-bit body warmth
                centerHz <= 1600 -> 290    // +2.9 dB studio 8K vocal presence
                centerHz <= 4500 -> 220    // +2.2 dB spatial width
                else -> 380                // +3.8 dB 8K ultra air
            }

            SoundQualityProfile.DOLBY_ATMOS_VISION_4K -> when {
                centerHz <= 90 -> 350
                centerHz <= 320 -> 190
                centerHz <= 1600 -> 250
                centerHz <= 4500 -> 190
                else -> 320
            }

            SoundQualityProfile.ULTRA_HD -> when {
                centerHz <= 90 -> 220      // +2.2 dB tight Hi-Res sub extension
                centerHz <= 320 -> 110     // +1.1 dB clean body warmth
                centerHz <= 1500 -> 190    // +1.9 dB studio vocal clarity
                centerHz <= 4500 -> 140    // +1.4 dB HD presence detail
                else -> 310                // +3.1 dB Ultra HD ultra-high air
            }

            SoundQualityProfile.DOLBY_ATMOS -> when {
                centerHz <= 90 -> 340      // +3.4 dB deep cinematic Atmos LFE
                centerHz <= 320 -> 170     // +1.7 dB full surround foundation
                centerHz <= 1600 -> 220    // +2.2 dB center spatial voice focus
                centerHz <= 4500 -> 160    // +1.6 dB room reflections & width
                else -> 290                // +2.9 dB overhead height shimmer
            }

            SoundQualityProfile.ULTRA_SMOOTH -> when {
                centerHz <= 90 -> 240
                centerHz <= 320 -> 150
                centerHz <= 1200 -> 110
                centerHz <= 4500 -> -80
                else -> 190
            }

            SoundQualityProfile.LOFI_WARM -> when {
                centerHz <= 90 -> 300
                centerHz <= 320 -> 260
                centerHz <= 1200 -> 60
                centerHz <= 4500 -> -220
                else -> -360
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

    fun setActive(active: Boolean) {
        if (!active) {
            runCatching { equalizer?.enabled = false }
            runCatching { bassBoost?.enabled = false }
            runCatching { virtualizer?.enabled = false }
            runCatching { loudnessEnhancer?.enabled = false }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { dynamicsProcessing?.enabled = false }
            }
        } else {
            applyProfile(currentProfile, currentDolbyAtmos)
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { dynamicsProcessing?.release() }
        }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        dynamicsProcessing = null
        attachedSessionId = 0
    }
}
