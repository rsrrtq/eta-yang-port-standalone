package io.github.mangi.eta.agent.tool

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import io.github.mangi.eta.agent.device.AgentNotificationHistoryService
import io.github.mangi.eta.agent.device.BoundedRootCommandExecutor
import io.github.mangi.eta.core.AgentLogger
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27, 36])
class StructuredDeviceCompatibilityTest {
    @Test
    fun oreoDiskstatsUsesCombinedSizesWithoutInventingDataBytes() {
        val result = StructuredStorageStats.parse("""
            Package Names: ["example.small","example.large"]
            App Sizes: [100,900]
            Cache Sizes: [20,300]
        """.trimIndent(), 1)!!
        assertTrue(result.getBoolean("ok"))
        assertFalse(result.getBoolean("data_breakdown_available"))
        val item = result.getJSONArray("items").getJSONObject(0)
        assertEquals("example.large", item.getString("package_name"))
        assertEquals(900L, item.getLong("total_bytes"))
        assertEquals(900L, item.getLong("app_and_data_bytes"))
        assertEquals(300L, item.getLong("cache_bytes"))
        assertTrue(item.isNull("app_bytes"))
        assertTrue(item.isNull("data_bytes"))
    }

    @Test
    fun newerDiskstatsPreservesBreakdownAndCountsCacheOnce() {
        val result = StructuredStorageStats.parse("""
            Package Names: ["example.code","example.data"]
            App Sizes: [500,100]
            App Data Sizes: [100,700]
            Cache Sizes: [50,200]
        """.trimIndent(), 10)!!
        assertTrue(result.getBoolean("data_breakdown_available"))
        val item = result.getJSONArray("items").getJSONObject(0)
        assertEquals("example.data", item.getString("package_name"))
        assertEquals(100L, item.getLong("app_bytes"))
        assertEquals(700L, item.getLong("data_bytes"))
        assertEquals(800L, item.getLong("total_bytes"))
    }

    @Test
    fun malformedOrIncompleteStatisticsNeverBecomeZeroSizedApps() {
        val required = "Package Names: [\"example.app\"]\nApp Sizes: [100]\nCache Sizes: [20]"
        listOf(
            "Latency: 1ms [512B Data Write]",
            required.replace("Cache Sizes: [20]", "Cache Sizes: []"),
            required.replace("App Sizes: [100]", "App Sizes: [\"invalid\"]"),
            required.replace("App Sizes: [100]", "App Sizes: [-1]"),
            required + "\nApp Data Sizes: broken",
            required + "\nApp Data Sizes: []",
            required.replace("App Sizes: [100]", "App Sizes: [9223372036854775807]") +
                "\nApp Data Sizes: [1]",
        ).forEach { assertNull(it, StructuredStorageStats.parse(it, 10)) }
        assertEquals(0, StructuredStorageStats.parse(
            "Package Names: []\nApp Sizes: []\nCache Sizes: []", 10,
        )!!.getJSONArray("items").length())
    }

    @Test
    fun rootedDeviceUsesAuthorizedListenerWithoutExecutingShell() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationListenerAccessGranted(
            ComponentName(context, AgentNotificationHistoryService::class.java), true,
        )
        val controller = Robolectric.buildService(AgentNotificationHistoryService::class.java).create()
        val service = controller.get()
        try {
            service.onListenerConnected()
            shadowOf(service).addActiveNotification("example.target", 1,
                Notification.Builder(context, "test").setContentTitle("Synthetic title").build())
            shadowOf(service).addActiveNotification("example.other", 2,
                Notification.Builder(context, "test").setContentTitle("Other title").build())
            rejectingRoot().use { root ->
                val tools = AgentStructuredDeviceTools(context, NoOpLogger, root, rootAvailable = { true })
                val result = tools.execute("recent_notifications",
                    JSONObject().put("package_name", "example.target"))!!
                assertTrue(result.sensitive)
                val json = JSONObject(result.content)
                assertTrue(json.getBoolean("ok"))
                assertEquals("notification_listener", json.getString("source"))
                assertEquals(1, json.getInt("count"))
                assertEquals("Synthetic title", json.getJSONArray("items").getJSONObject(0).getString("title"))
                val absent = JSONObject(tools.execute("recent_notifications",
                    JSONObject().put("package_name", "example.not.installed"))!!.content)
                assertTrue(absent.getBoolean("ok"))
                assertEquals(0, absent.getInt("count"))
            }
        } finally {
            controller.destroy()
        }
    }

    @Test
    @Config(sdk = [27])
    fun oreoWithoutListenerReportsMissingAccessWithoutTryingUnsupportedShell() {
        rejectingRoot().use { root ->
            val tools = AgentStructuredDeviceTools(RuntimeEnvironment.getApplication(), NoOpLogger, root,
                rootAvailable = { true })
            val result = JSONObject(tools.execute("recent_notifications", JSONObject())!!.content)
            assertFalse(result.getBoolean("ok"))
            assertEquals("NOTIFICATION_ACCESS_REQUIRED", result.getString("code"))
        }
    }

    @Test
    @Config(sdk = [27])
    fun disconnectedOreoListenerReportsConnectionStateWithoutTryingShell() {
        val context = RuntimeEnvironment.getApplication()
        val manager = context.getSystemService(NotificationManager::class.java)
        shadowOf(manager).setNotificationListenerAccessGranted(
            ComponentName(context, AgentNotificationHistoryService::class.java), true,
        )
        rejectingRoot().use { root ->
            val tools = AgentStructuredDeviceTools(context, NoOpLogger, root, rootAvailable = { true })
            val result = JSONObject(tools.execute("recent_notifications", JSONObject())!!.content)
            assertFalse(result.getBoolean("ok"))
            assertEquals("NOTIFICATION_LISTENER_UNAVAILABLE", result.getString("code"))
        }
    }

    private fun rejectingRoot() = BoundedRootCommandExecutor(NoOpLogger) {
        error("Notification compatibility must not launch a root shell")
    }

    private object NoOpLogger : AgentLogger {
        override fun debug(message: () -> String) = Unit
        override fun info(message: String) = Unit
        override fun warn(message: String) = Unit
        override fun error(message: String, throwable: Throwable?) = Unit
    }
}
