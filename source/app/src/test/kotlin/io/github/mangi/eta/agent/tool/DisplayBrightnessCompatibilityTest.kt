package io.github.mangi.eta.agent.tool

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayBrightnessCompatibilityTest {
    @Test fun usesTheDeviceMaximumInsteadOfAssuming255() {
        assertEquals(50.0, legacyBrightnessPercent(512, 1024)!!, 0.000001)
        assertEquals(50.0, legacyBrightnessPercent(127, 254)!!, 0.000001)
        assertEquals(100.0, legacyBrightnessPercent(4095, 4095)!!, 0.000001)
        assertEquals(0.0, legacyBrightnessPercent(0, 1024)!!, 0.000001)
    }

    @Test fun unknownOrInconsistentScalesRemainUnavailable() {
        assertNull(legacyBrightnessPercent(128, null))
        assertNull(legacyBrightnessPercent(null, 255))
        assertNull(legacyBrightnessPercent(0, 0))
        assertNull(legacyBrightnessPercent(128, -1))
        assertNull(legacyBrightnessPercent(-1, 255))
        assertNull(legacyBrightnessPercent(1024, 255))
    }
}
