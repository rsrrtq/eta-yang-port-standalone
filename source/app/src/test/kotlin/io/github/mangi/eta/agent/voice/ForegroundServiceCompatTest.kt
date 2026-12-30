package io.github.mangi.eta.agent.voice

import android.app.Application
import android.app.Notification
import android.app.Service
import android.content.Intent
import android.os.IBinder
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ForegroundServiceCompatTest {
    @Test
    @Config(sdk = [27])
    fun api27UsesLegacyTwoArgumentOverload() {
        val controller = Robolectric.buildService(CompatProbeService::class.java).create()
        try {
            val service = controller.get()
            service.startForegroundCompat(17, notification(service), 0x00000080)
        } finally {
            controller.destroy()
        }
    }

    @Test
    @Config(sdk = [29])
    fun api29AndAbovePreserveTheRequestedServiceType() {
        val controller = Robolectric.buildService(CompatProbeService::class.java).create()
        try {
            val service = controller.get()
            val type = 0x00000080
            service.startForegroundCompat(17, notification(service), type)
            assertEquals(type, service.foregroundServiceType)
        } finally {
            controller.destroy()
        }
    }

    private fun notification(service: Service): Notification =
        Notification.Builder(service)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("test")
            .build()

    class CompatProbeService : Service() {
        override fun onBind(intent: Intent?): IBinder? = null
    }
}
