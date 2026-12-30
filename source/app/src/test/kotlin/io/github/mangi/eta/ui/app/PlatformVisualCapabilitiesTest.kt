package io.github.mangi.eta.ui.app

import android.app.Application
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27], application = Application::class)
class PlatformVisualCapabilitiesTest {
    @Test
    fun runtimeShaderIsUnavailableBeforeApi33() {
        assertFalse(runtimeShaderSupportedForDevice())
    }
}
