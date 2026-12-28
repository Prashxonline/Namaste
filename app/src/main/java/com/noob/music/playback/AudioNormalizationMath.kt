/*
 * Adapted from vivizzz007/vivi-music (GPL-3.0) for NoobMusic.
 * Android-safe loudness normalization: quiet tracks get bounded positive LoudnessEnhancer boost;
 * loud tracks use linear PCM volume scaling to avoid OEM driver mute bugs on negative gain.
 */
package com.noob.music.playback

import kotlin.math.pow

internal data class NormalizationGainResult(
    val volumeScale: Float,
    val enhancerGainMb: Int,
)

internal object AudioNormalizationMath {
    const val MAX_ENHANCER_GAIN_MB = 500 // +5.0 dB max upward boost
    const val MIN_ENHANCER_GAIN_MB = 0   // Keep LoudnessEnhancer >= 0 mB per AOSP spec
    const val MIN_ATTENUATION_DB = -12f  // -12.0 dB max attenuation (~0.251x amplitude)

    fun compute(enabled: Boolean, loudnessDb: Float?): NormalizationGainResult {
        if (!enabled || loudnessDb == null || !loudnessDb.isFinite()) {
            return NormalizationGainResult(volumeScale = 1f, enhancerGainMb = 0)
        }
        val desiredGainDb = -loudnessDb
        return when {
            desiredGainDb < -0.05f -> {
                val clampedDb = desiredGainDb.coerceAtLeast(MIN_ATTENUATION_DB)
                val linearScale = 10f.pow(clampedDb / 20f).coerceIn(0.25f, 1f)
                NormalizationGainResult(volumeScale = linearScale, enhancerGainMb = 0)
            }
            desiredGainDb > 0.05f -> {
                val gainMb = (desiredGainDb * 100f).toInt()
                    .coerceIn(MIN_ENHANCER_GAIN_MB, MAX_ENHANCER_GAIN_MB)
                NormalizationGainResult(volumeScale = 1f, enhancerGainMb = gainMb)
            }
            else -> NormalizationGainResult(volumeScale = 1f, enhancerGainMb = 0)
        }
    }
}
