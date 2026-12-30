package io.github.mangi.eta.agent.tool

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.util.AtomicFile
import io.github.mangi.eta.agent.device.BoundedRootCommandExecutor
import io.github.mangi.eta.agent.terminal.DaemonStartResult
import io.github.mangi.eta.agent.terminal.DetachedTaskSupervisor
import io.github.mangi.eta.agent.terminal.ShellProcessSupervisor
import io.github.mangi.eta.agent.terminal.TerminalEnvironment
import io.github.mangi.eta.core.AgentLogger
import io.github.mangi.eta.agent.web.AgentWebTools
import io.github.mangi.eta.agent.web.WebHttpTransport
import okhttp3.OkHttpClient
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import org.json.JSONObject

/** Debug-only, DUMP-protected API 27 acceptance. Never persists tool payloads or logs. */
class ToolSelfCheckAcceptanceService : Service() {
    private val running = AtomicBoolean(false)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!running.compareAndSet(false, true)) return START_NOT_STICKY
        val runWeb = intent?.getBooleanExtra("web", false) == true
        val channel = "eta_tool_selfcheck_acceptance"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, "Local tool verification", NotificationManager.IMPORTANCE_LOW),
        )
        startForeground(6208, Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("ETA local tool verification")
            .build())
        thread(name = "eta-tool-selfcheck-acceptance") {
            val report = JSONObject().put("ok", false).put("code", "RUNNING")
            try {
                publish(report)
                // Only used by this explicitly triggered debug fixture. su still enforces the
                // device's existing grant; no grant request or permission setting is changed.
                BoundedRootCommandExecutor(QuietLogger, rootAvailable = { true }).use { root ->
                    val tools = AgentStructuredDeviceTools(this, QuietLogger, root, rootAvailable = { true })
                    report.put("top_storage_apps", check {
                        metadata(JSONObject(requireNotNull(tools.execute("top_storage_apps",
                            JSONObject().put("limit", 1))).content))
                    })
                    val absentPackage = "io.github.mangi.eta.acceptance.absent.probe" +
                        UUID.randomUUID().toString().replace("-", "")
                    report.put("recent_notifications", check {
                        metadata(JSONObject(requireNotNull(tools.execute("recent_notifications",
                            JSONObject().put("package_name", absentPackage).put("limit", 1))).content))
                    })
                    report.put("display_brightness", check {
                        val raw = JSONObject(requireNotNull(tools.execute("get_display_state", JSONObject())).content)
                        metadata(raw).also { safe ->
                            for (key in listOf("brightness_percent", "brightness_raw", "brightness_semantics", "brightness_source", "brightness_scale_source"))
                                if (raw.has(key)) safe.put(key, raw.get(key))
                        }
                    })
                }
                report.put("background_command", check { backgroundCommand() })
                // Defense in depth: this executor can never launch a shell or copy a database,
                // even if a backend changes between the metadata guard and the real tool call.
                BoundedRootCommandExecutor(QuietLogger, rootAvailable = { false }).use { deniedRoot ->
                    val privateTools = AgentPrivateDatabaseTools(this, deniedRoot)
                    val colorOsClockPresent = runCatching {
                        packageManager.getApplicationInfo("com.coloros.alarmclock", 0)
                    }.isSuccess
                    val inputPackage = Settings.Secure.getString(contentResolver,
                        Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
                    listOf(
                        "list_alarms" to !colorOsClockPresent,
                        "search_clipboard_history" to (inputPackage != "com.sohu.inputmethod.sogouoem"),
                        "get_health_summary" to (Build.VERSION.SDK_INT < 34),
                    ).forEach { (name, unsupported) ->
                        report.put(name, check {
                            if (unsupported) metadata(JSONObject(requireNotNull(
                                privateTools.execute(name, JSONObject().put("limit", 1))).content))
                            else JSONObject().put("ok", true).put("code", "SKIPPED_SUPPORTED_BACKEND")
                                .put("source", "backend_classification")
                        })
                    }
                }
                val ordinary = listOf("top_storage_apps", "recent_notifications", "background_command")
                    .all { report.getJSONObject(it).optBoolean("ok") }
                val expectedUnsupported = mapOf(
                    "list_alarms" to "CLOCK_BACKEND_UNSUPPORTED",
                    "search_clipboard_history" to "CLIPBOARD_BACKEND_UNSUPPORTED",
                    "get_health_summary" to "HEALTH_BACKEND_UNSUPPORTED",
                ).all { (name, code) -> report.getJSONObject(name).optString("code") in
                    setOf(code, "SKIPPED_SUPPORTED_BACKEND") }
                val notificationsEmpty = report.getJSONObject("recent_notifications").optInt("count", -1) == 0
                report.put("ok", ordinary && expectedUnsupported && notificationsEmpty)
                    .put("code", if (report.optBoolean("ok")) "COMPLETED" else "CHECK_FAILED")
                if (runWeb) {
                    WebHttpTransport(OkHttpClient()).use { transport ->
                        AgentWebTools(transport).use { web ->
                            repeat(2) { index ->
                                val started = SystemClock.elapsedRealtime()
                                report.put("web_search_${index + 1}", check {
                                    metadata(JSONObject(web.execute("web_search", JSONObject()
                                        .put("query", "Android developer documentation").put("max_results", 1))))
                                }.put("primary_host", "html.duckduckgo.com")
                                    .put("elapsed_ms", SystemClock.elapsedRealtime() - started))
                                publish(report.put("code", "RUNNING_WEB"))
                            }
                            val started = SystemClock.elapsedRealtime()
                            report.put("web_fetch_control", check {
                                metadata(JSONObject(web.execute("fetch_url", JSONObject()
                                    .put("url", "https://example.com").put("max_chars", 1000))))
                            }.put("host", "example.com")
                                .put("elapsed_ms", SystemClock.elapsedRealtime() - started))
                        }
                    }
                    val webPassed = listOf("web_search_1", "web_search_2", "web_fetch_control")
                        .all { report.getJSONObject(it).optBoolean("ok") }
                    report.put("ok", report.optBoolean("ok") && webPassed)
                        .put("code", if (report.optBoolean("ok")) "COMPLETED" else "CHECK_FAILED")
                }
            } catch (_: Exception) {
                report.put("ok", false).put("code", "SELF_CHECK_EXCEPTION")
            } finally {
                try { publish(report) } finally {
                    stopForeground(true)
                    stopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun backgroundCommand(): JSONObject {
        val work = File(cacheDir, "tool-selfcheck-" + UUID.randomUUID().toString())
        val daemon = File(work, "daemon")
        require(daemon.mkdirs())
        val supervisor = DetachedTaskSupervisor(
            logger = QuietLogger,
            recordsFile = File(work, "tasks.json"),
            daemonDir = daemon.absolutePath,
            rootAvailable = { true },
            oneShotSupervisor = ShellProcessSupervisor(rootAvailable = { true }, logger = QuietLogger),
        )
        var id: String? = null
        try {
            val started = supervisor.start(
                command = "sleep 1 & wait; exit 7",
                cwd = work.absolutePath,
                identity = "root",
                environment = TerminalEnvironment.ANDROID,
                commandTask = true,
                description = "debug metadata acceptance",
                timeoutMs = 15_000L,
            )
            if (started is DaemonStartResult.Failed)
                return JSONObject().put("ok", false).put("code", started.code)
            id = (started as DaemonStartResult.Started).task.id
            val deadline = SystemClock.elapsedRealtime() + 20_000L
            while (SystemClock.elapsedRealtime() < deadline) {
                val status = supervisor.list().firstOrNull { it.task.id == id }
                if (status != null && !status.running && status.task.completedAt != null) {
                    val passed = status.task.exitCode == 7 && status.task.endReason == null
                    return JSONObject().put("ok", passed)
                        .put("code", if (passed) "COMPLETED" else "UNEXPECTED_TASK_OUTCOME")
                        .put("source", "detached_task_supervisor")
                        .put("exitCode", status.task.exitCode ?: JSONObject.NULL)
                }
                Thread.sleep(100L)
            }
            return JSONObject().put("ok", false).put("code", "SELF_CHECK_TASK_TIMEOUT")
        } finally {
            id?.let { taskId ->
                if (supervisor.findTask(taskId)?.completedAt == null)
                    supervisor.stopCommand(taskId, "selfcheck_cleanup")
                supervisor.stop(taskId)
            }
            // This newly allocated directory contains only this fixture's synthetic command.
            work.deleteRecursively()
        }
    }

    private fun metadata(raw: JSONObject): JSONObject = JSONObject()
        .put("ok", raw.optBoolean("ok"))
        .also { safe ->
            for (key in listOf("code", "source", "provider", "fallback_from", "message")) {
                if (raw.has(key)) safe.put(key, raw.optString(key).take(80))
            }
            raw.optString("search_url").takeIf { it.isNotBlank() }?.let { url ->
                java.net.URI(url).host?.let { safe.put("host", it) }
            }
            if (raw.has("count")) safe.put("count", raw.optInt("count"))
            else raw.optJSONArray("items")?.let { safe.put("count", it.length()) }
        }

    private fun check(action: () -> JSONObject): JSONObject = try { action() }
        catch (_: Exception) { JSONObject().put("ok", false).put("code", "SELF_CHECK_EXCEPTION") }

    private fun publish(report: JSONObject) {
        val file = AtomicFile(File(cacheDir, "selfcheck-repair-result.json"))
        val stream = file.startWrite()
        try {
            stream.write(report.toString(2).toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (failure: Exception) {
            file.failWrite(stream)
            throw failure
        }
    }

    private object QuietLogger : AgentLogger {
        override fun debug(message: () -> String) = Unit
        override fun info(message: String) = Unit
        override fun warn(message: String) = Unit
        override fun error(message: String, throwable: Throwable?) = Unit
    }
}
