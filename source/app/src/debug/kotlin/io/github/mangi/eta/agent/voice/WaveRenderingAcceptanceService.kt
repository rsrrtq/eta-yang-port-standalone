package io.github.mangi.eta.agent.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log

/** Debug-only, shell-protected bitmap test. Does not draw over or dismiss the keyguard. */
class WaveRenderingAcceptanceService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val channel = "eta_wave_acceptance"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(channel, "Local waveform verification", NotificationManager.IMPORTANCE_LOW),
        )
        startForeground(6207, Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("ETA local waveform verification")
            .build())
        try {
            WaveAcceptanceActivity.writeBitmapEvidence(this)
        } catch (error: Exception) {
            Log.e("EtaWaveAcceptance", "bitmap-test-failed", error)
        } finally {
            stopForeground(true)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }
}
