package io.github.mangi.eta.agent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EtaWaveFallbackTest {
    @Test
    fun fittedAndEdgeToEdgeWindowsPlaceWaveInTheSameSafeBottomGap() {
        val density = 3f
        for ((rootBottom, bottomInset) in listOf(2160f to 144f, 2016f to 0f)) {
            val centerY = rootBottom - 36f * density + EtaWaveFallback.translationY(bottomInset, density)
            val composerBottom = rootBottom - bottomInset - 14f * density
            assertEquals(1992f, centerY, 0.01f)
            assertEquals(6f * density, centerY - composerBottom, 0.01f)
            assertTrue(centerY < rootBottom - bottomInset)
        }
    }

    @Test
    fun activeAndLevelProduceVisibleWaveAndRespondToInput() {
        val quiet = EtaWaveFallback.frame(time = 1f, active = true, level = 0f)
        val loud = EtaWaveFallback.frame(time = 1f, active = true, level = 1f)

        assertTrue(loud.amplitude > quiet.amplitude)
        assertTrue(loud.coreRadius > quiet.coreRadius)
        assertTrue(quiet.amplitude > 0f)
        assertNotEquals(
            EtaWaveFallback.waveY(0.3f, 0, quiet, height = 72f),
            EtaWaveFallback.waveY(0.3f, 0, quiet.copy(phase = quiet.phase + 1f), height = 72f),
        )
    }

    @Test
    fun layersAndInactiveStateRemainDrawablyDistinct() {
        val active = EtaWaveFallback.frame(time = 2f, active = true, level = 0.6f)
        val inactive = EtaWaveFallback.frame(time = 2f, active = false, level = 0.6f)

        assertEquals(3, (0..2).distinctBy { EtaWaveFallback.waveY(0.25f, it, active, 72f) }.size)
        assertNotEquals(active.phase, inactive.phase)
        assertTrue(EtaWaveFallback.frame(0f, active = false, level = 0f).amplitude > 0f)
    }
}
