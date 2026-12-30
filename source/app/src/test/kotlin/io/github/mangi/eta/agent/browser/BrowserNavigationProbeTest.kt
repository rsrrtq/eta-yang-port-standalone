package io.github.mangi.eta.agent.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserNavigationProbeTest {
    @Test fun sameUrlMainFrameRestartInvalidatesAnEarlierDocumentProbe() {
        val probe = BrowserNavigationProbe(7L, org.json.JSONObject().put("url", "https://same.test/"))
        assertTrue(isCurrentNavigationProbe(probe, 7L))
        // URL equality cannot rescue an observation made before a same-URL reload.
        assertFalse(isCurrentNavigationProbe(probe, 8L))
    }
}
