package io.github.mangi.eta.ui.screens.selfcheck

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.mangi.eta.agent.accessibility.AgentAccessibilityService
import io.github.mangi.eta.agent.device.AgentNotificationHistoryService
import io.github.mangi.eta.agent.device.RootAccess
import io.github.mangi.eta.agent.terminal.SharedFolderMounts
import io.github.mangi.eta.agent.tool.AgentPersonalContextTools
import io.github.mangi.eta.core.CrashRecorder
import io.github.mangi.eta.data.datastore.SettingsDataStore
import io.github.mangi.eta.data.db.EtaDatabase
import io.github.mangi.eta.ui.model.FeatureSelfCheckSnapshot
import java.io.File

/**
 * 采集功能自检所需的运行条件。每项独立容错：某项读取失败只影响该项，
 * 不阻塞整个自检页。调用方应在 IO 线程执行。
 */
internal suspend fun collectFeatureSelfCheckSnapshot(context: Context): FeatureSelfCheckSnapshot {
    val app = context.applicationContext
    val overlayGranted = runCatching { Settings.canDrawOverlays(app) }.getOrDefault(false)
    val notificationsEnabled = runCatching {
        app.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() ?: false
    }.getOrDefault(false)
    val notificationHistoryEnabled = runCatching {
        AgentNotificationHistoryService.isEnabled(app)
    }.getOrDefault(false)
    val accessibilityEnabled = runCatching { isAgentAccessibilityEnabled(app) }.getOrDefault(false)
    val ignoringBatteryOptimizations = runCatching {
        (app.getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isIgnoringBatteryOptimizations(app.packageName) ?: false
    }.getOrDefault(false)
    val usageAccessGranted = runCatching {
        AgentPersonalContextTools.hasUsageAccess(app)
    }.getOrDefault(false)
    runCatching { RootAccess.awaitOrRetryIfPreviouslyGranted(app, 1_500L) }
    val rootGranted = runCatching { RootAccess.isGranted }.getOrDefault(false)

    val database = runCatching { EtaDatabase.get(app) }.getOrNull()
    val readable = runCatching { database?.openHelper?.readableDatabase }.getOrNull()
    val databaseVersion = runCatching { readable?.version }.getOrNull()
    val conversationCount = readable?.let { queryCount(it, "conversations") } ?: 0
    val messageCount = readable?.let { queryCount(it, "conversation_messages") } ?: 0

    val crashCount = runCatching { CrashRecorder.records(app).size }.getOrDefault(0)
    val memoryAutoCompactEnabled = runCatching {
        SettingsDataStore.settings().memoryAutoCompactEnabled
    }.getOrNull()
    val memoryDir = File(app.filesDir, "memory")
    val memoryHotBytes = runCatching { File(memoryDir, "MEMORY.md").takeIf { it.isFile }?.length() ?: 0L }
        .getOrDefault(0L)
    val memoryArchiveBytes = runCatching {
        File(memoryDir, "MEMORY-ARCHIVE.md").takeIf { it.isFile }?.length() ?: 0L
    }.getOrDefault(0L)
    val sharedFolderCount = runCatching { SharedFolderMounts.current().size }.getOrDefault(0)

    return FeatureSelfCheckSnapshot(
        overlayGranted = overlayGranted,
        notificationsEnabled = notificationsEnabled,
        notificationHistoryEnabled = notificationHistoryEnabled,
        accessibilityEnabled = accessibilityEnabled,
        ignoringBatteryOptimizations = ignoringBatteryOptimizations,
        usageAccessGranted = usageAccessGranted,
        rootGranted = rootGranted,
        databaseVersion = databaseVersion,
        conversationCount = conversationCount,
        messageCount = messageCount,
        crashCount = crashCount,
        memoryAutoCompactEnabled = memoryAutoCompactEnabled,
        memoryHotBytes = memoryHotBytes,
        memoryArchiveBytes = memoryArchiveBytes,
        sharedFolderCount = sharedFolderCount,
    )
}

private fun isAgentAccessibilityEnabled(context: Context): Boolean {
    if (AgentAccessibilityService.isAvailable()) return true
    val expected = ComponentName(context, AgentAccessibilityService::class.java).flattenToString()
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ).orEmpty()
    return enabledServices.split(':').any { it.equals(expected, ignoreCase = true) }
}

private fun queryCount(database: SupportSQLiteDatabase, table: String): Int = runCatching {
    database.query("SELECT COUNT(*) FROM $table").use { cursor ->
        if (cursor.moveToFirst()) cursor.getInt(0) else 0
    }
}.getOrDefault(0)
