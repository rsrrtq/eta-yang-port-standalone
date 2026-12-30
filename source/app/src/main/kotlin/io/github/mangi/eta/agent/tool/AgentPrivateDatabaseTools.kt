package io.github.mangi.eta.agent.tool

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteDatabaseCorruptException
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import io.github.mangi.eta.agent.device.BoundedRootCommandExecutor
import io.github.mangi.eta.agent.model.AgentModelClient
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** 读取经过真机验证的固定数据库；路径、表、字段与查询均不接受模型输入。 */
internal class AgentPrivateDatabaseTools(
    private val context: Context,
    private val root: BoundedRootCommandExecutor,
    private val platformSdk: () -> Int = { Build.VERSION.SDK_INT },
    private val packageAvailable: (String) -> Boolean = { name ->
        try { context.packageManager.getApplicationInfo(name, 0); true }
        catch (_: android.content.pm.PackageManager.NameNotFoundException) { false }
    },
    private val packageVersion: (String) -> String? = { name ->
        try { context.packageManager.getPackageInfo(name, 0).versionName }
        catch (_: android.content.pm.PackageManager.NameNotFoundException) { null }
    },
    private val inputMethodPackage: () -> String? = {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')
    },
) {
    fun execute(name: String, args: JSONObject): AgentModelClient.ToolResult? = when (name) {
        "list_alarms" -> sensitive(readDatabase(CLOCK_DATABASE, "CLOCK_DATA_UNAVAILABLE") { listAlarms(it, args) })
        "list_active_timers" -> sensitive(
            if (packageVersion("com.android.alarmclock") == FLYME_CLOCK_VERSION) readFlymeTimerPreferences()
            else readDatabase(CLOCK_DATABASE, "CLOCK_DATA_UNAVAILABLE") { listTimers(it, args) },
        )
        "search_clipboard_history" -> sensitive(readDatabase(CLIPBOARD_DATABASE, "CLIPBOARD_HISTORY_UNAVAILABLE") { searchClipboard(it, args) })
        "get_health_summary" -> sensitive(readDatabase(HEALTH_DATABASE, "HEALTH_DATA_UNAVAILABLE") { healthSummary(it, args) })
        else -> null
    }

    private fun listAlarms(database: SQLiteDatabase, args: JSONObject): String {
        if (database.hasColumns("alarm_templates", FLYME_ALARM_COLUMNS)) {
            val limit = args.optInt("limit", 20).coerceIn(1, 50)
            val items = database.rows(
                table = "alarm_templates",
                columns = FLYME_ALARM_COLUMNS.toList(),
                selection = if (args.optBoolean("enabled_only", true)) "enabled=1" else null,
                order = "enabled DESC, hour ASC, minutes ASC, _id ASC",
                limit = limit,
            )
            return ok("list_alarms", items, limit, "meizu_flyme_alarmclock_7.4.0")
        }
        if (!database.hasColumns("alarms", setOf("_id", "hour", "minutes", "enabled", "alarmtime")))
            return error("CLOCK_SCHEMA_UNSUPPORTED", "当前时钟数据库结构暂不受支持")
        val limit = args.optInt("limit", 20).coerceIn(1, 50)
        val items = database.rows(
            table = "alarms",
            columns = listOf(
                "_id", "hour", "minutes", "daysofweek", "alarmtime", "enabled", "message",
                "vibrate", "deleteAfterUse", "workdaySwitch", "holidaySwitch", "snoozeTime",
            ),
            selection = if (args.optBoolean("enabled_only", true)) "enabled=1" else null,
            order = "enabled DESC, alarmtime ASC",
            limit = limit,
        )
        return ok("list_alarms", items, limit)
    }

    private fun listTimers(database: SQLiteDatabase, args: JSONObject): String {
        if (!database.hasColumns("timer_schedule", setOf("_id", "duration", "state", "alert_time"))) {
            return if (database.hasColumns("alarm_templates", FLYME_ALARM_COLUMNS))
                error("CLOCK_TIMER_BACKEND_UNSUPPORTED", "当前 Flyme 时钟数据库没有已验证的计时器表")
            else error("CLOCK_SCHEMA_UNSUPPORTED", "当前时钟数据库结构暂不受支持")
        }
        val limit = args.optInt("limit", 20).coerceIn(1, 50)
        val items = database.rows(
            table = "timer_schedule",
            columns = listOf(
                "_id", "description", "duration", "state", "first_start_time", "start_time",
                "remain_time", "pause_remain_time", "alert_time",
            ),
            selection = "state<>0",
            order = "alert_time ASC",
            limit = limit,
        )
        return ok("list_active_timers", items, limit)
    }

    /** Reads only the version-verified timer preference XML, with root and byte/time bounds. */
    private fun readFlymeTimerPreferences(): String {
        val userId = context.dataDir.parentFile?.name?.toIntOrNull()
            ?: return error("CLOCK_TIMER_DATA_UNAVAILABLE", "无法确定当前 Android 用户")
        val path = "/data/user/$userId/com.android.alarmclock/shared_prefs/com.android.alarmclock_preferences.xml"
        val command = buildString {
            append("[ -f ").append(shellQuote(path)).append(" ] || exit 21; ")
            append("[ ! -L ").append(shellQuote(path)).append(" ] || exit 22; ")
            append("[ \"$(stat -c %s ").append(shellQuote(path)).append(")\" -le ")
                .append(FlymeTimerPreferences.MAX_XML_BYTES).append(" ] || exit 23; ")
            append("cat ").append(shellQuote(path))
        }
        val result = root.execute(
            command,
            timeoutMillis = 8_000L,
            maxOutputBytes = FlymeTimerPreferences.MAX_XML_BYTES,
        )
        if (!result.ok) {
            val code = when {
                result.timedOut -> "DATABASE_READ_TIMEOUT"
                result.truncated -> "CLOCK_TIMER_XML_TOO_LARGE"
                result.exitCode == 21 -> "DATABASE_NOT_FOUND"
                result.exitCode == 22 -> "DATABASE_SOURCE_UNSAFE"
                result.exitCode == 23 -> "CLOCK_TIMER_XML_TOO_LARGE"
                result.errorCode.isNotBlank() -> result.errorCode
                else -> "CLOCK_TIMER_DATA_UNAVAILABLE"
            }
            return error(code, "Flyme 7.4.0 计时器偏好文件暂时不可读取")
        }
        if (result.truncated) return error("CLOCK_TIMER_XML_TOO_LARGE", "计时器偏好文件超过安全读取上限")
        return FlymeTimerPreferences.read(result.stdout, SystemClock.elapsedRealtime()).toString()
    }

    private fun searchClipboard(database: SQLiteDatabase, args: JSONObject): String {
        if (!database.hasColumns("CLIPBOARD_ITEM", setOf("TIME", "CONTENT"))) {
            return error("CLIPBOARD_SCHEMA_UNSUPPORTED", "当前剪贴板历史结构暂不受支持")
        }
        val limit = args.optInt("limit", 20).coerceIn(1, 50)
        val query = args.optString("query").trim()
        val items = database.rows(
            table = "CLIPBOARD_ITEM",
            columns = listOf("TIME", "CONTENT"),
            selection = query.takeIf(String::isNotBlank)?.let { "CONTENT LIKE ? ESCAPE '\\' COLLATE NOCASE" },
            selectionArgs = query.takeIf(String::isNotBlank)?.let { arrayOf("%${it.escapeLike()}%") },
            order = "TIME DESC",
            limit = limit,
        )
        return ok("search_clipboard_history", items, limit)
    }

    private fun healthSummary(database: SQLiteDatabase, args: JSONObject): String {
        val supported = database.hasColumns("steps_record_table", setOf("count", "end_time")) ||
            database.hasColumns("sleep_session_record_table", setOf("start_time", "end_time")) ||
            database.hasColumns("exercise_session_record_table", setOf("start_time", "end_time")) ||
            (database.hasColumns("heart_rate_record_table", setOf("row_id", "end_time")) &&
                database.hasColumns("heart_rate_record_series_table", setOf("parent_key", "beats_per_minute"))) ||
            database.hasColumns("weight_record_table", setOf("time", "weight")) ||
            database.hasColumns("oxygen_saturation_record_table", setOf("time", "percentage"))
        if (!supported) return error("HEALTH_SCHEMA_UNSUPPORTED", "当前健康数据库结构暂不受支持")
        val days = args.optInt("days", 7).coerceIn(1, 30)
        val cutoff = System.currentTimeMillis() - days * DAY_MS
        val summary = JSONObject()
        database.aggregate(
            "steps_record_table",
            "SELECT COUNT(*), COALESCE(SUM(count),0) FROM steps_record_table WHERE end_time>=?",
            cutoff,
        )?.let { summary.put("steps", JSONObject().put("records", it[0]).put("count", it[1])) }
        database.aggregate(
            "sleep_session_record_table",
            "SELECT COUNT(*), COALESCE(SUM(end_time-start_time),0) FROM sleep_session_record_table WHERE end_time>=?",
            cutoff,
        )?.let { summary.put("sleep", JSONObject().put("sessions", it[0]).put("duration_ms", it[1])) }
        database.aggregate(
            "exercise_session_record_table",
            "SELECT COUNT(*), COALESCE(SUM(end_time-start_time),0) FROM exercise_session_record_table WHERE end_time>=?",
            cutoff,
        )?.let { summary.put("exercise", JSONObject().put("sessions", it[0]).put("duration_ms", it[1])) }
        if (
            database.hasColumns("heart_rate_record_table", setOf("row_id", "end_time")) &&
            database.hasColumns("heart_rate_record_series_table", setOf("parent_key", "beats_per_minute"))
        ) {
            database.rawQuery(
                "SELECT COUNT(*), MIN(beats_per_minute), MAX(beats_per_minute), AVG(beats_per_minute) " +
                    "FROM heart_rate_record_series_table WHERE parent_key IN " +
                    "(SELECT row_id FROM heart_rate_record_table WHERE end_time>=?)",
                arrayOf(cutoff.toString()),
            ).use { cursor ->
                if (cursor.moveToFirst() && cursor.getLong(0) > 0) {
                    summary.put(
                        "heart_rate",
                        JSONObject()
                            .put("samples", cursor.getLong(0))
                            .put("min_bpm", cursor.getLong(1))
                            .put("max_bpm", cursor.getLong(2))
                            .put("avg_bpm", cursor.getDouble(3)),
                    )
                }
            }
        }
        database.latestMeasurement("weight_record_table", "time", "weight", cutoff)
            ?.let { summary.put("latest_weight_kg", it / 1_000.0) }
        database.latestMeasurement("oxygen_saturation_record_table", "time", "percentage", cutoff)
            ?.let { summary.put("latest_oxygen_saturation", it) }
        return JSONObject()
            .put("ok", true)
            .put("tool", "get_health_summary")
            .put("window_days", days)
            .put("summary", summary)
            .toString()
    }

    private fun readDatabase(source: DatabaseSource, unavailableCode: String, block: (SQLiteDatabase) -> String): String =
        synchronized(snapshotLock) {
            val selectedSource = when (source) {
                CLOCK_DATABASE -> when {
                    packageAvailable("com.coloros.alarmclock") -> CLOCK_DATABASE
                    packageVersion("com.android.alarmclock") == FLYME_CLOCK_VERSION -> FLYME_CLOCK_DATABASE
                    else -> null
                }
                else -> source
            }
            val compatibilityError = when (source) {
                CLOCK_DATABASE -> if (selectedSource == null)
                    error("CLOCK_BACKEND_UNSUPPORTED", "当前设备未提供已验证的时钟数据源") else null
                CLIPBOARD_DATABASE -> if (inputMethodPackage() != "com.sohu.inputmethod.sogouoem")
                    error("CLIPBOARD_BACKEND_UNSUPPORTED", "当前输入法未提供受支持的剪贴板历史数据源") else null
                HEALTH_DATABASE -> if (platformSdk() < 34)
                    error("HEALTH_BACKEND_UNSUPPORTED", "当前 Android 版本未提供受支持的系统 Health Connect 数据源") else null
                else -> null
            }
            if (compatibilityError != null) return@synchronized compatibilityError
            val userId = context.dataDir.parentFile?.name?.toIntOrNull()
                ?: return@synchronized error(unavailableCode, "无法确定当前 Android 用户")
            val selected = selectedSource ?: source
            val sourcePath = selected.path.replace("{user}", userId.toString())
            val snapshot = createSnapshot(sourcePath, selected.maxBytes)
            if (snapshot.file == null) return@synchronized error(snapshot.code, snapshot.message)
            val snapshotFile = snapshot.file
            try {
                runCatching {
                    SQLiteDatabase.openDatabase(
                        snapshotFile.absolutePath,
                        null,
                        SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                    ).use(block)
                }.getOrElse {
                    if (it is SQLiteDatabaseCorruptException) error("DATABASE_CORRUPT", "数据源快照损坏，无法读取")
                    else error(unavailableCode, source.unavailableMessage)
                }
            } finally {
                deleteSnapshot(snapshotFile)
            }
        }

    private data class SnapshotResult(val file: File? = null, val code: String = "", val message: String = "")

    private fun createSnapshot(source: String, maxBytes: Long): SnapshotResult {
        cleanupStaleSnapshots()
        val snapshot = runCatching { File.createTempFile(SNAPSHOT_PREFIX, ".db", context.cacheDir) }.getOrNull()
            ?: return SnapshotResult(code = "DATABASE_SNAPSHOT_FAILED", message = "无法创建数据源快照")
        val command = buildString {
            append("[ -f ").append(shellQuote(source)).append(" ] || exit 21; ")
            append("[ ! -L ").append(shellQuote(source)).append(" ] || exit 22; ")
            append("[ \"\$(stat -c %s ").append(shellQuote(source)).append(")\" -le ").append(maxBytes).append(" ] || exit 23; ")
            append("cp ").append(shellQuote(source)).append(' ').append(shellQuote(snapshot.absolutePath)).append(" || exit 24; ")
            listOf("-wal", "-shm", "-journal").forEach { suffix ->
                val extraSource = source + suffix
                val extraTarget = snapshot.absolutePath + suffix
                append("if [ -f ").append(shellQuote(extraSource)).append(" ]; then ")
                append("[ ! -L ").append(shellQuote(extraSource)).append(" ] || exit 25; ")
                append("[ \"\$(stat -c %s ").append(shellQuote(extraSource)).append(")\" -le ").append(maxBytes).append(" ] || exit 26; ")
                append("cp ").append(shellQuote(extraSource)).append(' ').append(shellQuote(extraTarget)).append(" || exit 24; fi; ")
            }
        }
        val result = root.execute(command, timeoutMillis = 15_000L, maxOutputBytes = 8 * 1024)
        if (result.ok) return SnapshotResult(file = snapshot)
        deleteSnapshot(snapshot)
        val failure = privateDatabaseSnapshotFailure(result)
        return SnapshotResult(code = failure.first, message = failure.second)
    }

    private fun SQLiteDatabase.rows(
        table: String,
        columns: List<String>,
        selection: String?,
        selectionArgs: Array<String>? = null,
        order: String,
        limit: Int,
    ): JSONArray {
        val available = tableColumns(table)
        val projection = columns.filter(available::contains)
        return JSONArray().also { rows ->
            query(table, projection.toTypedArray(), selection, selectionArgs, null, null, order, limit.toString()).use { cursor ->
                while (cursor.moveToNext()) rows.put(cursor.toJson())
            }
        }
    }

    private fun SQLiteDatabase.aggregate(table: String, query: String, cutoff: Long): LongArray? {
        if (tableColumns(table).isEmpty()) return null
        return runCatching {
            rawQuery(query, arrayOf(cutoff.toString())).use { cursor ->
                if (!cursor.moveToFirst()) null else longArrayOf(cursor.getLong(0), cursor.getLong(1))
            }
        }.getOrNull()
    }

    private fun SQLiteDatabase.latestMeasurement(table: String, timeColumn: String, valueColumn: String, cutoff: Long): Double? {
        if (!hasColumns(table, setOf(timeColumn, valueColumn))) return null
        return rawQuery(
            "SELECT $valueColumn FROM $table WHERE $timeColumn>=? ORDER BY $timeColumn DESC LIMIT 1",
            arrayOf(cutoff.toString()),
        ).use { cursor -> if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getDouble(0) else null }
    }

    private fun SQLiteDatabase.hasColumns(table: String, required: Set<String>): Boolean =
        tableColumns(table).containsAll(required)

    private fun SQLiteDatabase.tableColumns(table: String): Set<String> = runCatching {
        rawQuery("PRAGMA table_info($table)", null).use { cursor ->
            val name = cursor.getColumnIndex("name")
            buildSet { while (cursor.moveToNext()) add(cursor.getString(name)) }
        }
    }.getOrDefault(emptySet())

    private fun Cursor.toJson(): JSONObject = JSONObject().also { row ->
        for (index in 0 until columnCount) {
            if (isNull(index)) continue
            val value: Any = when (getType(index)) {
                Cursor.FIELD_TYPE_INTEGER -> getLong(index)
                Cursor.FIELD_TYPE_FLOAT -> getDouble(index)
                Cursor.FIELD_TYPE_STRING -> getString(index).take(MAX_FIELD_CHARS)
                else -> continue
            }
            row.put(getColumnName(index), value)
        }
    }

    private fun ok(tool: String, items: JSONArray, limit: Int, source: String? = null): String = JSONObject()
        .put("ok", true)
        .put("tool", tool)
        .put("items", items)
        .put("count", items.length())
        .put("truncated", items.length() == limit)
        .also { json -> source?.let { json.put("source", it) } }
        .toString()

    private fun cleanupStaleSnapshots() {
        context.cacheDir.listFiles()?.filter { it.name.startsWith(SNAPSHOT_PREFIX) }?.forEach(File::delete)
    }

    private fun deleteSnapshot(snapshot: File) {
        listOf("", "-wal", "-shm", "-journal").forEach { File(snapshot.absolutePath + it).delete() }
    }

    private fun String.escapeLike(): String = replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    private fun shellQuote(value: String): String = "'" + value.replace("'", "'\\''") + "'"
    private fun error(code: String, message: String): String = JSONObject().put("ok", false).put("code", code).put("message", message).toString()
    private fun sensitive(content: String) = AgentModelClient.ToolResult(content = content, sensitive = true)

    private data class DatabaseSource(val path: String, val maxBytes: Long, val unavailableMessage: String)

    private companion object {
        val snapshotLock = Any()
        const val SNAPSHOT_PREFIX = "eta-private-data-"
        const val MAX_FIELD_CHARS = 4_000
        const val DAY_MS = 24L * 60 * 60 * 1_000
        const val FLYME_CLOCK_VERSION = "7.4.0"
        val FLYME_ALARM_COLUMNS = setOf(
            "_id", "hour", "minutes", "daysofweek", "enabled", "vibrate", "label", "ringtone",
            "delete_after_use",
        )
        val CLOCK_DATABASE = DatabaseSource(
            "/data/user_de/{user}/com.coloros.alarmclock/databases/alarms.db",
            32L * 1024 * 1024,
            "ColorOS 时钟数据暂时不可访问",
        )
        val FLYME_CLOCK_DATABASE = DatabaseSource(
            "/data/user/{user}/com.android.alarmclock/databases/alarms.db",
            32L * 1024 * 1024,
            "Flyme 时钟数据暂时不可访问",
        )
        val CLIPBOARD_DATABASE = DatabaseSource(
            "/data/user/{user}/com.sohu.inputmethod.sogouoem/databases/clipboard_db",
            32L * 1024 * 1024,
            "当前输入法没有可访问的剪贴板历史",
        )
        val HEALTH_DATABASE = DatabaseSource(
            "/data/system_ce/{user}/healthconnect/healthconnect.db",
            256L * 1024 * 1024,
            "系统健康数据暂时不可访问",
        )
    }
}

/** Classify fixed-command diagnostics without returning private paths or raw stderr. */
internal fun privateDatabaseSnapshotFailure(result: BoundedRootCommandExecutor.Result): Pair<String, String> = when {
    result.timedOut -> "DATABASE_READ_TIMEOUT" to "读取数据源快照超时"
    result.errorCode.isNotBlank() -> result.errorCode to "数据源读取权限或执行环境不可用"
    result.exitCode == 21 -> "DATABASE_NOT_FOUND" to "数据源数据库不存在或无法定位，无法判断是否存在记录"
    result.exitCode == 22 || result.exitCode == 25 -> "DATABASE_SOURCE_UNSAFE" to "数据源路径不受支持"
    result.exitCode == 23 || result.exitCode == 26 -> "DATABASE_TOO_LARGE" to "数据源超过读取大小限制"
    else -> "DATABASE_SNAPSHOT_FAILED" to "数据源快照无法读取"
}
