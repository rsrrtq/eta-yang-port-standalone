package io.github.mangi.eta.agent.browser

import android.app.Application
import android.net.Uri
import android.os.Looper
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.time.Duration
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class BrowserNavigationReadinessTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun completeNewDocumentSucceedsWithoutPageFinished() {
        val fixture = Fixture()
        val result = fixture.navigate()
        assertTrue(result.getBoolean("ok"))
        assertTrue(result.getBoolean("load_complete"))
        assertFalse(result.getBoolean("partial"))
        assertEquals("load", result.getString("wait_until"))
        assertEquals(0, fixture.view.stops)
    }

    @Test fun slowSubresourcesReturnExplicitDomReadyPartialAtDeadline() {
        val fixture = Fixture(readyState = "interactive")
        val result = fixture.navigate(timeoutMs = 1_500L)
        assertTrue("partial navigate failed: $result", result.getBoolean("ok"))
        assertFalse(result.getBoolean("load_complete"))
        assertTrue(result.getBoolean("partial"))
        assertTrue(result.getBoolean("is_loading"))
        assertEquals("domcontentloaded", result.getString("readiness"))
        assertTrue(result.getString("warning").isNotBlank())
        assertEquals(0, fixture.view.stops)
    }

    @Test fun oldDocumentAndLateFinishCannotMakePendingNavigationSucceed() {
        val fixture = Fixture(newId = "old")
        fixture.onLoad = {
            fixture.client.onPageCommitVisible(fixture.view, TARGET)
            fixture.client.onPageFinished(fixture.view, TARGET)
            fixture.client.onPageFinished(fixture.view, OLD)
        }
        val result = fixture.navigate()
        assertFalse(result.getBoolean("ok"))
        assertEquals("NAVIGATION_TIMEOUT", result.getString("code"))
        assertTrue(result.getString("readiness") in setOf("old_document", "probe_unavailable", "probe_stale"))
        assertFalse(fixture.session.snapshots.value.hasCommittedPage)
        val read = fixture.execute(JSONObject().put("action", "get_readable"))
        assertEquals("NO_PAGE", read.getString("code"))
    }

    @Test fun sameUrlRequiresReplacementDocument() {
        assertFalse(Fixture(newId = "old", initialUrl = TARGET).navigate().getBoolean("ok"))
        assertTrue(Fixture(initialUrl = TARGET).navigate().getBoolean("ok"))
    }

    @Test fun coldWebViewWaitsForInitialBlankDocumentBeforeTargetNavigation() {
        val fixture = Fixture(initialUrl = null, unavailableProbes = 2)
        val result = fixture.navigate()
        assertTrue("cold-start navigate failed: $result", result.getBoolean("ok"))
        assertEquals(2, fixture.view.loadUrls.size)
        assertEquals("about:blank", fixture.view.loadUrls.first())
        assertEquals(TARGET, fixture.view.loadUrls.last())
    }

    @Test fun coldWebViewWithoutScriptableBaselineFailsBeforeLoadingTarget() {
        val fixture = Fixture(initialUrl = null, neverScriptable = true)
        val result = fixture.navigate(timeoutMs = 500L)
        assertFalse(result.getBoolean("ok"))
        assertEquals("DOCUMENT_BASELINE_UNAVAILABLE", result.getString("code"))
        assertEquals(listOf("about:blank"), fixture.view.loadUrls)
        assertFalse(fixture.session.snapshots.value.hasCommittedPage)
    }

    @Test fun recreatedWebViewBootstrapsDespiteEarlierMainFrameSerials() {
        val fixture = Fixture(initialUrl = null, initialFrameSerial = 12L)
        assertTrue(fixture.navigate().getBoolean("ok"))
        assertEquals(listOf("about:blank", TARGET), fixture.view.loadUrls)
    }

    @Test fun coldNavigationStillRejectsTheInitialDocumentWithTargetUrl() {
        val fixture = Fixture(initialUrl = null, newId = "initial-blank")
        val result = fixture.navigate()
        assertFalse(result.getBoolean("ok"))
        assertEquals("NAVIGATION_TIMEOUT", result.getString("code"))
        assertFalse(fixture.session.snapshots.value.hasCommittedPage)
        assertEquals("NO_PAGE", fixture.execute(JSONObject().put("action", "get_readable")).getString("code"))
    }

    @Test fun transientBaselineProbeFailureDoesNotClearExistingPage() {
        val fixture = Fixture(unavailableProbes = 2)
        assertTrue(fixture.navigate().getBoolean("ok"))
        assertEquals(listOf(TARGET), fixture.view.loadUrls)
    }

    @Test fun redirectAndLateCallbackUseActualNewDocumentUrl() {
        val fixture = Fixture()
        val finalUrl = "$TARGET/final"
        fixture.onLoad = {
            fixture.view.actualUrl = finalUrl
            fixture.view.document.put("url", finalUrl)
            fixture.client.onPageStarted(fixture.view, finalUrl, null)
            fixture.client.onPageFinished(fixture.view, TARGET)
            fixture.client.onPageCommitVisible(fixture.view, OLD)
        }
        val result = fixture.navigate()
        assertTrue(result.getBoolean("ok"))
        assertEquals(finalUrl, result.getString("url"))
        assertTrue(result.getBoolean("redirected"))
    }

    @Test fun httpAndNetworkErrorsCannotBecomeDomSuccess() {
        for (code in listOf("HTTP_503", "NETWORK_ERROR")) {
            val fixture = Fixture()
            fixture.onLoad = {
                if (code == "HTTP_503") fixture.client.onReceivedHttpError(fixture.view,
                    request(TARGET), WebResourceResponse("text/html", "utf-8", 503,
                        "Unavailable", emptyMap(), null))
                else fixture.session.failMainFrameNetworkNavigation(fixture.view, TARGET, true)
                fixture.client.onPageFinished(fixture.view, TARGET)
            }
            val result = fixture.navigate()
            assertFalse(result.getBoolean("ok"))
            assertEquals("$code: $result", code, result.getString("code"))
        }
    }

    @Test fun cancelAndRendererExitCannotBecomeDomSuccess() {
        val cancelled = Fixture()
        cancelled.onLoad = { cancelled.session.stopFromUser() }
        val result = cancelled.navigate()
        assertFalse(result.getBoolean("ok"))
        assertEquals("CANCELLED", result.getString("code"))
        val renderer = Fixture()
        renderer.onLoad = {
            renderer.client.onRenderProcessGone(renderer.view, object : RenderProcessGoneDetail() {
                override fun didCrash() = true
                override fun rendererPriorityAtExit() = 0
            })
        }
        assertEquals("RENDERER_GONE", renderer.navigate().getString("code"))
    }

    @Test fun unavailableLoadingAndWebViewErrorDocumentsFailClosed() {
        val readiness = BrowserNavigationReadiness("old")
        assertFalse(readiness.observe(null, TARGET))
        assertFalse(readiness.observe(document("new", TARGET, "loading"), TARGET))
        assertFalse(readiness.observe(document("new", TARGET).put("error_page", true), TARGET))
        assertFalse(readiness.observe(document("new", OLD), TARGET))
        assertFalse(BrowserNavigationReadiness("").observe(document("new", TARGET), TARGET))
        for (code in listOf("HTTP_404", "NETWORK_ERROR", "CANCELLED", "RENDERER_GONE")) {
            val failed = BrowserNavigationReadiness("old")
            failed.fail(code)
            assertFalse(failed.observe(document("new", TARGET), TARGET))
            assertFalse(failed.loadComplete)
        }
    }

    private inner class Fixture(
        private val readyState: String = "complete",
        private val newId: String = "new",
        initialUrl: String? = OLD,
        private val unavailableProbes: Int = 0,
        private val neverScriptable: Boolean = false,
        initialFrameSerial: Long = 0L,
    ) {
        val session = AgentBrowserSession()
        val client = AgentBrowserSession::class.java.declaredClasses.single { it.simpleName == "BrowserClient" }
            .getDeclaredConstructor(AgentBrowserSession::class.java).apply { isAccessible = true }
            .newInstance(session) as WebViewClient
        var onLoad: () -> Unit = {}
        val view = RecordingView(initialUrl)
        inner class RecordingView(initialUrl: String?) : WebView(context) {
            var actualUrl: String? = initialUrl
            var document = initialUrl?.let { document("old", it) } ?: JSONObject()
            var stops = 0
            var unavailableProbeCount = 0
            val loadUrls = mutableListOf<String>()
            override fun getUrl() = actualUrl
            override fun loadUrl(url: String) {
                loadUrls += url
                actualUrl = url
                document = if (url == "about:blank") document("initial-blank", url)
                    else document(newId, url, readyState)
                client.onPageStarted(this, url, null)
                onLoad()
            }
            override fun stopLoading() { stops++ }
            override fun evaluateJavascript(script: String, callback: ValueCallback<String>?) {
                if (neverScriptable || unavailableProbeCount < unavailableProbes) {
                    unavailableProbeCount++
                    callback?.onReceiveValue(null)
                    return
                }
                callback?.onReceiveValue(JSONObject.quote(JSONObject().put("ok", true)
                    .put("value", document).toString()))
            }
        }
        init {
            session.initialize(context)
            setField("webView", view)
            setField("initialDocumentPending", initialUrl == null)
            setField("mainFrameStartSerial", initialFrameSerial)
            setField("currentUrl", initialUrl.orEmpty())
            setField("committedMainFrameUrl", initialUrl.orEmpty())
        }
        private fun setField(name: String, value: Any) {
            AgentBrowserSession::class.java.getDeclaredField(name).apply { isAccessible = true }.set(session, value)
        }
        fun navigate(timeoutMs: Long = 500L) = execute(JSONObject().put("action", "navigate").put("url", TARGET).put("timeout_ms", timeoutMs))
        fun execute(args: JSONObject): JSONObject {
            val task = FutureTask { session.execute(context, args, "navigation-test", "test") }
            val worker = Thread(task).apply { start() }
            try {
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
                while (!task.isDone && System.nanoTime() < deadline) {
                    shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
                    Thread.sleep(2)
                }
                assertTrue("navigation did not finish", task.isDone)
                return JSONObject(task.get(1, TimeUnit.SECONDS).content)
            } finally {
                worker.interrupt()
                worker.join(1_000)
            }
        }
    }

    private fun document(id: String, url: String, state: String = "complete") = JSONObject()
        .put("document_id", id).put("url", url).put("ready_state", state)
        .put("has_document", true).put("error_page", false)

    private fun request(url: String) = object : WebResourceRequest {
        override fun getUrl() = Uri.parse(url)
        override fun isForMainFrame() = true
        override fun isRedirect() = false
        override fun hasGesture() = false
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = emptyMap<String, String>()
    }

    private companion object {
        const val OLD = "https://old.example.test/"
        const val TARGET = "https://navigation.example.test/"
    }
}
