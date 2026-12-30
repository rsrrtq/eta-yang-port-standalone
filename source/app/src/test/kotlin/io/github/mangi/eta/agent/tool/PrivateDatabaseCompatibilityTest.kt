package io.github.mangi.eta.agent.tool

import android.app.Application
import android.content.ContextWrapper
import java.io.File
import android.database.sqlite.SQLiteDatabase
import io.github.mangi.eta.agent.device.BoundedRootCommandExecutor
import io.github.mangi.eta.core.AgentLogger
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27], application = Application::class)
class PrivateDatabaseCompatibilityTest {
    @Test fun meizuApi27ReportsUnsupportedBackendsBeforeRequestingRoot() {
        var rootChecks = 0
        val root = BoundedRootCommandExecutor(NoopLogger, rootAvailable = { rootChecks++; false })
        try {
            val tools = AgentPrivateDatabaseTools(RuntimeEnvironment.getApplication(), root,
                platformSdk = { 27 }, packageAvailable = { false }, inputMethodPackage = { "com.meizu.flyme.input" })
            for ((name, expected) in listOf("list_alarms" to "CLOCK_BACKEND_UNSUPPORTED",
                "list_active_timers" to "CLOCK_BACKEND_UNSUPPORTED",
                "get_health_summary" to "HEALTH_BACKEND_UNSUPPORTED",
                "search_clipboard_history" to "CLIPBOARD_BACKEND_UNSUPPORTED")) {
                val result = requireNotNull(tools.execute(name, JSONObject()))
                val json = JSONObject(result.content)
                assertFalse(json.getBoolean("ok"))
                assertEquals(expected, json.getString("code"))
                assertTrue(result.sensitive)
            }
            assertEquals(0, rootChecks)
        } finally { root.close() }
    }

    @Test fun missingDataPermissionAndSnapshotFailuresRemainDistinct() {
        fun result(exit: Int, timeout: Boolean = false) = BoundedRootCommandExecutor.Result(exit, "", "private-data", timeout, false)
        assertEquals("ROOT_REQUIRED", privateDatabaseSnapshotFailure(BoundedRootCommandExecutor.Result.failed("ROOT_REQUIRED")).first)
        assertEquals("DATABASE_NOT_FOUND", privateDatabaseSnapshotFailure(result(21)).first)
        assertEquals("DATABASE_TOO_LARGE", privateDatabaseSnapshotFailure(result(23)).first)
        assertEquals("DATABASE_TOO_LARGE", privateDatabaseSnapshotFailure(result(26)).first)
        assertEquals("DATABASE_SOURCE_UNSAFE", privateDatabaseSnapshotFailure(result(22)).first)
        assertEquals("DATABASE_SOURCE_UNSAFE", privateDatabaseSnapshotFailure(result(25)).first)
        assertEquals("DATABASE_READ_TIMEOUT", privateDatabaseSnapshotFailure(result(-2, true)).first)
        assertEquals("DATABASE_READ_TIMEOUT", privateDatabaseSnapshotFailure(result(-2, true).copy(errorCode = "ROOT_OUTPUT_FAILED")).first)
        assertEquals("DATABASE_SNAPSHOT_FAILED", privateDatabaseSnapshotFailure(result(24)).first)
        assertFalse(privateDatabaseSnapshotFailure(result(24)).second.contains("private-data"))
    }

    @Test fun unsupportedSchemaIsDifferentFromARecognizedButEmptyDatabase() {
        val root = BoundedRootCommandExecutor(NoopLogger, rootAvailable = { false })
        try {
            val tools = AgentPrivateDatabaseTools(RuntimeEnvironment.getApplication(), root)
            fun query(method: String, database: SQLiteDatabase): JSONObject {
                val reader = AgentPrivateDatabaseTools::class.java.getDeclaredMethod(method,
                    SQLiteDatabase::class.java, JSONObject::class.java).apply { isAccessible = true }
                return JSONObject(reader.invoke(tools, database, JSONObject()) as String)
            }
            SQLiteDatabase.create(null).use { database ->
                assertEquals("HEALTH_SCHEMA_UNSUPPORTED", query("healthSummary", database).getString("code"))
                database.execSQL("CREATE TABLE alarms (_id INTEGER, hour INTEGER, minutes INTEGER, enabled INTEGER)")
                assertEquals("CLOCK_SCHEMA_UNSUPPORTED", query("listAlarms", database).getString("code"))
                database.execSQL("CREATE TABLE timer_schedule (_id INTEGER, duration INTEGER, state INTEGER)")
                assertEquals("CLOCK_SCHEMA_UNSUPPORTED", query("listTimers", database).getString("code"))
                database.execSQL("CREATE TABLE steps_record_table (count INTEGER, end_time INTEGER)")
                val health = query("healthSummary", database)
                assertTrue(health.getBoolean("ok"))
                assertEquals(0, health.getJSONObject("summary").getJSONObject("steps").getInt("records"))
                database.execSQL("CREATE TABLE CLIPBOARD_ITEM (TIME INTEGER, CONTENT TEXT)")
                val clipboard = query("searchClipboard", database)
                assertTrue(clipboard.getBoolean("ok"))
                assertEquals(0, clipboard.getInt("count"))
            }
        } finally { root.close() }
    }

    @Test fun verifiedFlymeClockTemplatesAndTimerPreferencesUseTheirVerifiedBackends() {
        var rootChecks = 0
        val root = BoundedRootCommandExecutor(NoopLogger, rootAvailable = { rootChecks++; false })
        try {
            val context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
                override fun getDataDir() = File("/data/user/0/io.github.mangi.eta")
            }
            val tools = AgentPrivateDatabaseTools(context, root,
                packageAvailable = { false }, packageVersion = { name ->
                    if (name == "com.android.alarmclock") "7.4.0" else null
                })
            val timerWithoutRoot = JSONObject(requireNotNull(tools.execute("list_active_timers", JSONObject())).content)
            assertFalse(timerWithoutRoot.getBoolean("ok"))
            assertEquals("ROOT_REQUIRED", timerWithoutRoot.getString("code"))
            assertEquals(1, rootChecks)

            SQLiteDatabase.create(null).use { database ->
                database.execSQL("CREATE TABLE alarm_templates (_id INTEGER, hour INTEGER, minutes INTEGER, daysofweek INTEGER, enabled INTEGER, vibrate INTEGER, label TEXT, ringtone TEXT, delete_after_use INTEGER)")
                database.execSQL("INSERT INTO alarm_templates VALUES (1, 7, 30, 127, 1, 1, 'synthetic alarm', 'tone://test', 0)")
                val reader = AgentPrivateDatabaseTools::class.java.getDeclaredMethod("listAlarms",
                    SQLiteDatabase::class.java, JSONObject::class.java).apply { isAccessible = true }
                val result = JSONObject(reader.invoke(tools, database, JSONObject()) as String)
                assertTrue(result.getBoolean("ok"))
                assertEquals("meizu_flyme_alarmclock_7.4.0", result.getString("source"))
                assertEquals(1, result.getInt("count"))
                assertEquals("synthetic alarm", result.getJSONArray("items").getJSONObject(0).getString("label"))
            }
        } finally { root.close() }
    }

    private object NoopLogger : AgentLogger {
        override fun debug(message: () -> String) = Unit
        override fun info(message: String) = Unit
        override fun warn(message: String) = Unit
        override fun error(message: String, throwable: Throwable?) = Unit
    }
}
