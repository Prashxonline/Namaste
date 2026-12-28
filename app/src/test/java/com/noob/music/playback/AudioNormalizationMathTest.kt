package com.noob.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioNormalizationMathTest {

    @Test
    fun disabledOrMissingLoudnessReturnsUnity() {
        assertEquals(NormalizationGainResult(1f, 0), AudioNormalizationMath.compute(false, -8f))
        assertEquals(NormalizationGainResult(1f, 0), AudioNormalizationMath.compute(true, null))
        assertEquals(NormalizationGainResult(1f, 0), AudioNormalizationMath.compute(true, Float.NaN))
    }

    @Test
    fun quietTrackUsesBoundedPositiveEnhancerBoost() {
        val mild = AudioNormalizationMath.compute(true, -2.5f)
        assertEquals(1f, mild.volumeScale, 0.001f)
        assertEquals(250, mild.enhancerGainMb)

        val veryQuiet = AudioNormalizationMath.compute(true, -20f)
        assertEquals(1f, veryQuiet.volumeScale, 0.001f)
        assertEquals(AudioNormalizationMath.MAX_ENHANCER_GAIN_MB, veryQuiet.enhancerGainMb)
    }

    @Test
    fun loudTrackAttenuatesVolumeWithoutNegativeEnhancerGain() {
        val loud = AudioNormalizationMath.compute(true, 6f)
        assertEquals(0, loud.enhancerGainMb)
        assertTrue(loud.volumeScale in 0.49f..0.52f)

        val extreme = AudioNormalizationMath.compute(true, 30f)
        assertEquals(0, extreme.enhancerGainMb)
        assertTrue(extreme.volumeScale in 0.25f..0.26f)
    }
}
