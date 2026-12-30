package io.github.mangi.eta.agent.voice

import android.app.Activity
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.widget.TextView
import org.json.JSONObject

/** Debug-only local verification. No microphone capture, audio playback, or network requests. */
class ForegroundCompatibilityAcceptanceActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val results = JSONObject()
    private var cleanedUp = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "Eta 前台服务兼容性验收" })
        ForegroundCompatibilityProbeService.results.clear()
        handler.postDelayed({ runProbe("recording") { runProbe("playback") { runReadAloud() } } }, 500)
    }

    private fun runProbe(mode: String, next: () -> Unit) {
        try {
            startService(Intent(this, ForegroundCompatibilityProbeService::class.java).putExtra("mode", mode))
        } catch (failure: RuntimeException) {
            ForegroundCompatibilityProbeService.results[mode] = failure.javaClass.simpleName
        }
        handler.postDelayed({
            results.put(mode, ForegroundCompatibilityProbeService.results[mode] ?: "missing service result")
            next()
        }, 500)
    }

    private fun runReadAloud() {
        try {
            ReadAloudPlaybackService.start(this) {}
        } catch (failure: RuntimeException) {
            results.put("readAloudStartError", failure.javaClass.simpleName)
        }
        handler.postDelayed({
            val notifications = getSystemService(NotificationManager::class.java).activeNotifications
            results.put("readAloud", if (notifications.any { it.id == 4204 }) "passed" else "foreground notification missing")
            results.put("sdk", android.os.Build.VERSION.SDK_INT)
            results.put("scope", "foreground promotion only; no audio or cloud calls")
            results.put("passed", listOf("recording", "playback", "readAloud").all { results.optString(it) == "passed" })
            cleanup()
            results.put("cleanupCompleted", true)
            java.io.File(filesDir, "foreground-compatibility-acceptance.json").writeText(results.toString(2))
            Log.i("EtaFgsAcceptance", results.toString())
            finish()
        }, 800)
    }

    private fun cleanup() {
        if (cleanedUp) return
        cleanedUp = true
        ReadAloudPlaybackService.stop(this)
        stopService(Intent(this, ForegroundCompatibilityProbeService::class.java))
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        cleanup()
        super.onDestroy()
    }
}

/** Calls the production speech foreground promotion using an app-owned Service. */
class ForegroundCompatibilityProbeService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val mode = intent?.getStringExtra("mode") ?: return START_NOT_STICKY.also { stopSelf() }
        val foreground = AssistantSpeechForeground(this)
        try {
            when (mode) {
                "recording" -> foreground.recording()
                "playback" -> foreground.playback()
                else -> error("Unknown mode")
            }
            results[mode] = "passed"
            results["${mode}NotificationObserved"] =
                getSystemService(NotificationManager::class.java).activeNotifications.any { it.id == 4203 }.toString()
        } catch (failure: RuntimeException) {
            results[mode] = failure.javaClass.simpleName
        } catch (failure: LinkageError) {
            results[mode] = failure.javaClass.simpleName
        } finally {
            foreground.stop()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    companion object {
        val results = mutableMapOf<String, String>()
    }
}
