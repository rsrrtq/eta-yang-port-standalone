package io.github.mangi.eta.ui.model

import androidx.compose.runtime.Immutable
import io.github.mangi.eta.R
import java.util.Locale

/** 第 06 层功能自检：目标 Room schema 版本。 */
internal const val FEATURE_SELF_CHECK_EXPECTED_DB_VERSION = 26

@Immutable
enum class FeatureSelfCheckState {
    Ok,
    Missing,
    Builtin,
}

@Immutable
enum class FeatureSelfCheckAction {
    Overlay,
    Notifications,
    NotificationHistory,
    Accessibility,
    BatteryOptimization,
    UsageAccess,
    SystemEnhance,
}

@Immutable
data class FeatureSelfCheckItemUi(
    val id: String,
    val titleRes: Int,
    val detailRes: Int,
    val detailArgs: List<Any> = emptyList(),
    val state: FeatureSelfCheckState,
    val action: FeatureSelfCheckAction? = null,
)

@Immutable
data class FeatureSelfCheckSectionUi(
    val id: String,
    val titleRes: Int,
    val items: List<FeatureSelfCheckItemUi>,
)

@Immutable
data class FeatureSelfCheckUiState(
    val sections: List<FeatureSelfCheckSectionUi>,
) {
    val totalCount: Int get() = sections.sumOf { it.items.size }
    val problemCount: Int
        get() = sections.sumOf { section ->
            section.items.count { it.state == FeatureSelfCheckState.Missing }
        }
    val allReady: Boolean get() = totalCount > 0 && problemCount == 0
}

/** 采集器读取的原始运行条件；纯数据便于在 JVM 单测中构造。 */
internal data class FeatureSelfCheckSnapshot(
    val overlayGranted: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val notificationHistoryEnabled: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val ignoringBatteryOptimizations: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val rootGranted: Boolean = false,
    val databaseVersion: Int? = null,
    val conversationCount: Int = 0,
    val messageCount: Int = 0,
    val crashCount: Int = 0,
    val memoryAutoCompactEnabled: Boolean? = null,
    val memoryHotBytes: Long = 0L,
    val memoryArchiveBytes: Long = 0L,
    val sharedFolderCount: Int = 0,
)

internal fun formatFeatureSelfCheckBytes(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    return when {
        safe < 1024L -> "$safe B"
        safe < 1024L * 1024L -> String.format(Locale.ROOT, "%.1f KB", safe / 1024.0)
        else -> String.format(Locale.ROOT, "%.2f MB", safe / (1024.0 * 1024.0))
    }
}

/**
 * 把原始运行条件映射为自检报告。纯函数：不访问 Android API，便于主机测试。
 * 只有可操作的缺失条件才计入待处理；用户可选的关闭项仍显示为正常。
 */
internal fun buildFeatureSelfCheckState(
    snapshot: FeatureSelfCheckSnapshot,
    expectedDatabaseVersion: Int = FEATURE_SELF_CHECK_EXPECTED_DB_VERSION,
): FeatureSelfCheckUiState {
    val environment = listOf(
        FeatureSelfCheckItemUi(
            id = "overlay",
            titleRes = R.string.feature_self_check_overlay_title,
            detailRes = R.string.feature_self_check_overlay_detail,
            state = if (snapshot.overlayGranted) FeatureSelfCheckState.Ok else FeatureSelfCheckState.Missing,
            action = if (snapshot.overlayGranted) null else FeatureSelfCheckAction.Overlay,
        ),
        FeatureSelfCheckItemUi(
            id = "notifications",
            titleRes = R.string.feature_self_check_notifications_title,
            detailRes = R.string.feature_self_check_notifications_detail,
            state = if (snapshot.notificationsEnabled) FeatureSelfCheckState.Ok else FeatureSelfCheckState.Missing,
            action = if (snapshot.notificationsEnabled) null else FeatureSelfCheckAction.Notifications,
        ),
        FeatureSelfCheckItemUi(
            id = "notification_history",
            titleRes = R.string.feature_self_check_notification_history_title,
            detailRes = R.string.feature_self_check_notification_history_detail,
            state = if (snapshot.notificationHistoryEnabled) FeatureSelfCheckState.Ok else FeatureSelfCheckState.Missing,
            action = if (snapshot.notificationHistoryEnabled) null else FeatureSelfCheckAction.NotificationHistory,
        ),
        FeatureSelfCheckItemUi(
            id = "accessibility",
            titleRes = R.string.feature_self_check_accessibility_title,
            detailRes = R.string.feature_self_check_accessibility_detail,
            state = if (snapshot.accessibilityEnabled) FeatureSelfCheckState.Ok else FeatureSelfCheckState.Missing,
            action = if (snapshot.accessibilityEnabled) null else FeatureSelfCheckAction.Accessibility,
        ),
        FeatureSelfCheckItemUi(
            id = "background",
            titleRes = R.string.feature_self_check_background_title,
            detailRes = R.string.feature_self_check_background_detail,
            state = if (snapshot.ignoringBatteryOptimizations) FeatureSelfCheckState.Ok else FeatureSelfCheckState.Missing,
            action = if (snapshot.ignoringBatteryOptimizations) null else FeatureSelfCheckAction.BatteryOptimization,
        ),
        FeatureSelfCheckItemUi(
            id = "usage_access",
            titleRes = R.string.feature_self_check_usage_access_title,
            detailRes = R.string.feature_self_check_usage_access_detail,
            state = if (snapshot.usageAccessGranted) FeatureSelfCheckState.Ok else FeatureSelfCheckState.Missing,
            action = if (snapshot.usageAccessGranted) null else FeatureSelfCheckAction.UsageAccess,
        ),
        FeatureSelfCheckItemUi(
            id = "root",
            titleRes = R.string.feature_self_check_root_title,
            detailRes = R.string.feature_self_check_root_detail,
            state = if (snapshot.rootGranted) FeatureSelfCheckState.Ok else FeatureSelfCheckState.Missing,
            action = if (snapshot.rootGranted) null else FeatureSelfCheckAction.SystemEnhance,
        ),
    )

    val databaseItem = if (snapshot.databaseVersion != null) {
        FeatureSelfCheckItemUi(
            id = "database",
            titleRes = R.string.feature_self_check_database_title,
            detailRes = R.string.feature_self_check_database_detail_ok,
            detailArgs = listOf(
                snapshot.databaseVersion,
                expectedDatabaseVersion,
                snapshot.conversationCount,
                snapshot.messageCount,
            ),
            state = if (snapshot.databaseVersion == expectedDatabaseVersion) {
                FeatureSelfCheckState.Ok
            } else {
                FeatureSelfCheckState.Missing
            },
        )
    } else {
        FeatureSelfCheckItemUi(
            id = "database",
            titleRes = R.string.feature_self_check_database_title,
            detailRes = R.string.feature_self_check_database_detail_missing,
            state = FeatureSelfCheckState.Missing,
        )
    }
    val crashItem = FeatureSelfCheckItemUi(
        id = "crash",
        titleRes = R.string.feature_self_check_crash_title,
        detailRes = if (snapshot.crashCount == 0) {
            R.string.feature_self_check_crash_detail_none
        } else {
            R.string.feature_self_check_crash_detail_some
        },
        detailArgs = if (snapshot.crashCount == 0) emptyList() else listOf(snapshot.crashCount),
        state = FeatureSelfCheckState.Ok,
    )
    val memoryItem = when (snapshot.memoryAutoCompactEnabled) {
        null -> FeatureSelfCheckItemUi(
            id = "memory",
            titleRes = R.string.feature_self_check_memory_title,
            detailRes = R.string.feature_self_check_memory_detail_unreadable,
            state = FeatureSelfCheckState.Missing,
        )
        true -> FeatureSelfCheckItemUi(
            id = "memory",
            titleRes = R.string.feature_self_check_memory_title,
            detailRes = R.string.feature_self_check_memory_detail_on,
            detailArgs = listOf(
                formatFeatureSelfCheckBytes(snapshot.memoryHotBytes),
                formatFeatureSelfCheckBytes(snapshot.memoryArchiveBytes),
            ),
            state = FeatureSelfCheckState.Ok,
        )
        false -> FeatureSelfCheckItemUi(
            id = "memory",
            titleRes = R.string.feature_self_check_memory_title,
            detailRes = R.string.feature_self_check_memory_detail_off,
            state = FeatureSelfCheckState.Ok,
        )
    }
    val sharedFoldersItem = if (snapshot.sharedFolderCount > 0) {
        FeatureSelfCheckItemUi(
            id = "shared_folders",
            titleRes = R.string.feature_self_check_shared_folders_title,
            detailRes = R.string.feature_self_check_shared_folders_detail_count,
            detailArgs = listOf(snapshot.sharedFolderCount),
            state = FeatureSelfCheckState.Ok,
        )
    } else {
        FeatureSelfCheckItemUi(
            id = "shared_folders",
            titleRes = R.string.feature_self_check_shared_folders_title,
            detailRes = R.string.feature_self_check_shared_folders_detail_none,
            state = FeatureSelfCheckState.Ok,
        )
    }
    val storage = listOf(databaseItem, crashItem, memoryItem, sharedFoldersItem)

    fun builtin(id: String, titleRes: Int, detailRes: Int) = FeatureSelfCheckItemUi(
        id = "builtin_$id",
        titleRes = titleRes,
        detailRes = detailRes,
        state = FeatureSelfCheckState.Builtin,
    )

    val builtins = listOf(
        builtin(
            "tool_gate",
            R.string.feature_self_check_builtin_tool_gate_title,
            R.string.feature_self_check_builtin_tool_gate_detail,
        ),
        builtin(
            "attach_replay",
            R.string.feature_self_check_builtin_attach_replay_title,
            R.string.feature_self_check_builtin_attach_replay_detail,
        ),
        builtin(
            "context_compaction",
            R.string.feature_self_check_builtin_context_compaction_title,
            R.string.feature_self_check_builtin_context_compaction_detail,
        ),
        builtin(
            "memory_archive",
            R.string.feature_self_check_builtin_memory_archive_title,
            R.string.feature_self_check_builtin_memory_archive_detail,
        ),
        builtin(
            "chat_draft",
            R.string.feature_self_check_builtin_chat_draft_title,
            R.string.feature_self_check_builtin_chat_draft_detail,
        ),
        builtin(
            "crash_recorder",
            R.string.feature_self_check_builtin_crash_recorder_title,
            R.string.feature_self_check_builtin_crash_recorder_detail,
        ),
        builtin(
            "chunked_text",
            R.string.feature_self_check_builtin_chunked_text_title,
            R.string.feature_self_check_builtin_chunked_text_detail,
        ),
        builtin(
            "corrupt_record",
            R.string.feature_self_check_builtin_corrupt_record_title,
            R.string.feature_self_check_builtin_corrupt_record_detail,
        ),
        builtin(
            "multi_session",
            R.string.feature_self_check_builtin_multi_session_title,
            R.string.feature_self_check_builtin_multi_session_detail,
        ),
    )

    return FeatureSelfCheckUiState(
        sections = listOf(
            FeatureSelfCheckSectionUi(
                id = "environment",
                titleRes = R.string.feature_self_check_section_environment,
                items = environment,
            ),
            FeatureSelfCheckSectionUi(
                id = "storage",
                titleRes = R.string.feature_self_check_section_storage,
                items = storage,
            ),
            FeatureSelfCheckSectionUi(
                id = "builtin",
                titleRes = R.string.feature_self_check_section_builtin,
                items = builtins,
            ),
        ),
    )
}
