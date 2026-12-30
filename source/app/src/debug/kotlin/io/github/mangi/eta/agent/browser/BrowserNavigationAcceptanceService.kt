package io.github.mangi.eta.agent.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.AtomicFile
import io.github.mangi.eta.agent.device.BoundedRootCommandExecutor
import io.github.mangi.eta.agent.tool.AgentPrivateDatabaseTools
import io.github.mangi.eta.core.AgentLogger
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import org.json.JSONArray
import org.json.JSONObject

/** Synthetic pages in a separate session; shared WebView cookies are never cleared. */
class BrowserNavigationAcceptanceService : Service() {
    private val active = AtomicBoolean(false)
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!active.compareAndSet(false, true)) return START_NOT_STICKY
        val includePublic = intent?.getBooleanExtra("public", false) == true
        val includeClock = intent?.getBooleanExtra("clock", false) == true
        val channel = "eta_browser_navigation_acceptance"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, "Local navigation verification", NotificationManager.IMPORTANCE_LOW))
        startForeground(6209, Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("ETA local navigation verification").build())
        thread(name = "eta-browser-navigation-acceptance") {
            val result = JSONObject().put("state", "RUNNING").put("ok", false)
            try {
                publish(result)
                FixtureServer().use { server ->
                    val session = AgentBrowserSession()
                    try {
                        val cases = JSONArray()
                        fun execute(name: String, url: String, timeout: Long, marker: String?, success: Boolean,
                            expectedCode: String? = null, expectedPartial: Boolean = false) {
                            val started = SystemClock.elapsedRealtime()
                            val nav = JSONObject(session.execute(this, JSONObject()
                                .put("action", "navigate").put("url", url).put("timeout_ms", timeout),
                                "debug-navigation-acceptance", name).content)
                            val entry = JSONObject().put("name", name).put("elapsed_ms", SystemClock.elapsedRealtime() - started)
                                .put("navigation", metadata(nav))
                            val read = JSONObject(session.execute(this, JSONObject().put("action", "get_text")
                                .put("selector", "body"),
                                "debug-navigation-acceptance", "$name-read").content)
                            val readable = read.optBoolean("ok")
                            val found = marker == null || read.optJSONObject("value")?.optString("text")
                                ?.contains(marker) == true || read.optString("text").contains(marker)
                            val partialVerified = !expectedPartial || (nav.optBoolean("partial") &&
                                nav.has("load_complete") && !nav.optBoolean("load_complete") &&
                                nav.optString("readiness") == "domcontentloaded")
                            val staleReadRejected = name != "uncommitted-navigation" || !readable
                            entry.put("readable_ok", readable).put("expected_marker_found", found)
                                .put("read", metadata(read)).put("partial_verified", partialVerified)
                                .put("stale_read_rejected", staleReadRejected)
                                .put("passed", nav.optBoolean("ok") == success &&
                                    (expectedCode == null || nav.optString("code") == expectedCode) &&
                                    (!success || (readable && found)) && partialVerified && staleReadRejected)
                            cases.put(entry)
                            result.put("cases", cases)
                            publish(result)
                        }
                        execute("slow-subresource", server.url("/slow"), 2000, "ETA_CURRENT_DOCUMENT", true, expectedPartial = true)
                        execute("redirect-to-readable", server.url("/redirect"), 2000, "ETA_CURRENT_DOCUMENT", true, expectedPartial = true)
                        execute("new-document-before-stall", server.url("/ready"), 3000, "ETA_PREVIOUS_DOCUMENT", true)
                        execute("uncommitted-navigation", server.url("/never"), 1200, null, false, "NAVIGATION_TIMEOUT")
                        execute("http-error-is-not-ready-success", server.url("/error"), 2000, null, false, "HTTP_503")
                        if (includePublic) execute("public-iana", "https://www.iana.org/domains/reserved", 10000, "IANA", true)
                    } finally {
                        session.interruptAgentAction()
                        val released = CountDownLatch(1)
                        Handler(Looper.getMainLooper()).post {
                            try { session.releaseIdlePage(dispose = true) } finally { released.countDown() }
                        }
                        released.await(5, TimeUnit.SECONDS)
                    }
                }
                val browserOkay = result.optJSONArray("cases")?.let { cases ->
                    (0 until cases.length()).all { cases.getJSONObject(it).optBoolean("passed") }
                } == true
                if (includeClock) result.put("meizu_clock", verifyClockReadOnly())
                val clockOkay = !includeClock || result.optJSONObject("meizu_clock")?.optBoolean("ok") == true
                result.put("ok", browserOkay && clockOkay).put("state", "COMPLETED")
            } catch (failure: Exception) {
                result.put("ok", false).put("state", "FAILED").put("exception_type", failure.javaClass.name)
            } finally {
                try { publish(result) } finally { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            }
        }
        return START_NOT_STICKY
    }

    private fun metadata(raw: JSONObject): JSONObject = JSONObject().also { safe ->
        for (key in listOf("ok", "code", "status", "is_loading", "http_status", "wait_until",
                "load_complete", "document_ready", "navigation_timed_out", "warning", "ready_state",
                "readiness", "partial", "document_ready_state"))
            if (raw.has(key)) safe.put(key, raw.get(key))
    }
    private fun verifyClockReadOnly(): JSONObject {
        val root = BoundedRootCommandExecutor(NoopLogger, rootAvailable = { true })
        return try {
            val tools = AgentPrivateDatabaseTools(this, root)
            val alarms = JSONObject(requireNotNull(tools.execute("list_alarms", JSONObject().put("limit", 1))).content)
            val timers = JSONObject(requireNotNull(tools.execute("list_active_timers", JSONObject().put("limit", 1))).content)
            JSONObject().put("ok", alarms.optBoolean("ok") &&
                timers.optBoolean("ok") && timers.optString("source") == "meizu_flyme_alarmclock_7.4.0_preferences")
                .put("alarm_ok", alarms.optBoolean("ok"))
                .put("alarm_code", alarms.optString("code").takeIf(String::isNotBlank) ?: JSONObject.NULL)
                .put("alarm_count", alarms.optInt("count", 0))
                .put("alarm_source", alarms.optString("source").takeIf(String::isNotBlank) ?: JSONObject.NULL)
                .put("timer_ok", timers.optBoolean("ok"))
                .put("timer_count", timers.optInt("count", 0))
                .put("timer_source", timers.optString("source"))
                .put("timer_code", timers.optString("code"))
        } catch (_: Exception) {
            JSONObject().put("ok", false).put("code", "CLOCK_SELF_CHECK_FAILED")
        } finally { root.close() }
    }
    private object NoopLogger : AgentLogger {
        override fun debug(message: () -> String) = Unit
        override fun info(message: String) = Unit
        override fun warn(message: String) = Unit
        override fun error(message: String, throwable: Throwable?) = Unit
    }
    private fun publish(value: JSONObject) {
        val file = AtomicFile(File(cacheDir, "browser-navigation-acceptance.json"))
        val stream = file.startWrite()
        try { stream.write(value.toString(2).toByteArray(Charsets.UTF_8)); file.finishWrite(stream) }
        catch (failure: Exception) { file.failWrite(stream); throw failure }
    }
    private class FixtureServer : java.io.Closeable {
        private val closed = AtomicBoolean(false)
        private val release = CountDownLatch(1)
        private val clients = Collections.synchronizedSet(mutableSetOf<Socket>())
        private val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        private val acceptor = thread(name = "eta-navigation-fixture-server", isDaemon = true) {
            while (!closed.get()) {
                val socket = try { server.accept() } catch (_: Exception) { break }
                clients.add(socket)
                thread(name = "eta-navigation-fixture-client", isDaemon = true) {
                    try { socket.use { serve(it) } } catch (_: Exception) { /* closed at cleanup */ }
                    finally { clients.remove(socket) }
                }
            }
        }
        fun url(path: String) = "http://127.0.0.1:${server.localPort}$path"
        private fun serve(socket: Socket) {
            socket.soTimeout = 5000
            val reader = socket.getInputStream().bufferedReader(Charsets.US_ASCII)
            val path = reader.readLine()?.split(' ')?.getOrNull(1) ?: return
            while (!reader.readLine().isNullOrEmpty()) { /* headers */ }
            if (path == "/never" || path == "/pending-image") {
                release.await(45, TimeUnit.SECONDS)
                return
            }
            val body = when (path) {
                "/slow" -> "<!doctype html><html><head><title>Synthetic current page</title></head><body><main><h1>ETA_CURRENT_DOCUMENT</h1><p>Readable while image is pending.</p></main><img src='/pending-image'></body></html>"
                "/error" -> "<!doctype html><html><body><h1>ETA_HTTP_ERROR_DOCUMENT</h1></body></html>"
                else -> "<!doctype html><html><body><main><h1>ETA_PREVIOUS_DOCUMENT</h1><p>A previous document cannot confirm a new navigation.</p></main></body></html>"
            }.toByteArray(Charsets.UTF_8)
            val status = when (path) { "/error" -> "503 Service Unavailable"; "/redirect" -> "302 Found"; else -> "200 OK" }
            val headers = "HTTP/1.1 $status\r\n" + (if (path == "/redirect") "Location: /slow\r\n" else "") +
                "Content-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"
            socket.getOutputStream().apply { write(headers.toByteArray(Charsets.US_ASCII)); write(body); flush() }
        }
        override fun close() {
            closed.set(true); release.countDown(); server.close()
            synchronized(clients) { clients.forEach { runCatching { it.close() } } }
            acceptor.join(1000)
        }
    }
}
