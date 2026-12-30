package io.github.mangi.eta.agent.voice

import android.os.Bundle
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.lifecycleScope
import io.github.mangi.eta.data.model.AppearanceSettings
import io.github.mangi.eta.ui.app.AgentAppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import org.json.JSONObject

/** Debug-only local acceptance fixture. Audio is drained in memory, never saved or uploaded. */
class WaveAcceptanceActivity : ComponentActivity() {
    private var level by mutableFloatStateOf(0f)
    private var listening by mutableStateOf(false)
    private var recorder: SpeechRecorder? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        writeBitmapEvidence(this)
        val mode = intent.getStringExtra("mode") ?: "quiet"
        val holdToTalk = intent.getBooleanExtra("hold", false)
        level = if (mode == "loud") 1f else 0f
        listening = mode != "mic"
        setContent {
            AgentAppTheme(appearance = AppearanceSettings(), applyInterfaceScale = false) {
                val density = LocalDensity.current.density
                var entrance by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxSize().background(Color(0xFF202428)).onGloballyPositioned {
                    Log.i("EtaWaveAcceptance", "root=${it.size} density=$density mode=$mode hold=$holdToTalk")
                }) {
                    EtaVoicePanel(
                        speechLevel = { level }, state = EtaVoiceUiState(), input = "",
                        speech = EtaSpeechState(
                            phase = if (listening) EtaSpeechPhase.LISTENING else EtaSpeechPhase.STARTING,
                            holdToTalk = holdToTalk,
                        ),
                        recognitionEnabled = true, entranceComplete = entrance,
                        onEntranceFinished = { entrance = true }, onContentReady = {},
                        onInputFocus = {}, onMicrophone = {}, onCancelSpeech = { finish() },
                        onFinishSpeech = { finish() }, onOpenSpeechSettings = {}, onKeyboard = {},
                        inputFocusRequestKey = -1, canOpenConversation = false,
                        handoffRunning = false, exitRequested = false, onInputChange = {},
                        onSuggestionClick = {}, onSubmit = {}, onStop = {}, onClose = { finish() },
                        onOpenConversation = {},
                    )
                }
                LaunchedEffect(Unit) { Log.i("EtaWaveAcceptance", "fixture-ready mode=$mode") }
            }
        }
        if (mode == "mic") {
            val capture = SpeechRecorder().also { recorder = it }
            lifecycleScope.launch(Dispatchers.IO) { for (ignored in capture.frames) { /* drain without retaining */ } }
            lifecycleScope.launch {
                var count = 0
                try {
                    capture.record(
                        onReady = { runOnUiThread { listening = true }; Log.i("EtaWaveAcceptance", "microphone-ready") },
                        onLevel = { value ->
                            runOnUiThread { level = value }
                            if (++count % 5 == 0) Log.i("EtaWaveAcceptance", "microphone-level=$value")
                        },
                    )
                } catch (error: Exception) {
                    Log.e("EtaWaveAcceptance", "microphone-failed", error)
                }
            }
        }
    }

    override fun onStop() {
        recorder?.cancel()
        super.onStop()
    }

    companion object {
    /** Exercise the production renderer without depending on an Activity being resumed. */
    fun writeBitmapEvidence(context: Context) {
        val dir = File(context.getExternalFilesDir(null), "wave-acceptance").apply { mkdirs() }
        val background = 0xFF202428.toInt()
        fun render(time: Float, level: Float, name: String): IntArray {
            val bitmap = Bitmap.createBitmap(1080, 216, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(background)
            CanvasDrawScope().draw(
                density = Density(3f), layoutDirection = LayoutDirection.Ltr,
                canvas = Canvas(bitmap.asImageBitmap()), size = Size(1080f, 216f),
            ) { drawFallbackWave(time = time, active = true, level = level) }
            File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return IntArray(1080 * 216).also {
                bitmap.getPixels(it, 0, 1080, 0, 0, 1080, 216)
                bitmap.recycle()
            }
        }
        val quiet = render(0f, 0f, "quiet")
        val moved = render(1f, 0f, "moved")
        val loud = render(0f, 1f, "loud")
        val visible = quiet.count { it != background }
        val phaseChanges = quiet.indices.count { quiet[it] != moved[it] }
        val levelChanges = quiet.indices.count { quiet[it] != loud[it] }
        val report = JSONObject()
            .put("sdk", Build.VERSION.SDK_INT).put("renderer", "production drawFallbackWave / software bitmap")
            .put("visiblePixels", visible).put("phaseChangedPixels", phaseChanges)
            .put("levelChangedPixels", levelChanges)
            .put("passed", visible > 100 && phaseChanges > 100 && levelChanges > 100)
            .put("screenVisibilityVerified", false)
        File(dir, "render-report.json").writeText(report.toString(2))
        Log.i("EtaWaveAcceptance", "bitmap-evidence=$report")
    }
    }
}
