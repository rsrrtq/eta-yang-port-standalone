package io.github.mangi.eta.ui.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureSelfCheckUiStateTest {
    private fun readySnapshot() = FeatureSelfCheckSnapshot(
        overlayGranted = true,
        notificationsEnabled = true,
        notificationHistoryEnabled = true,
        accessibilityEnabled = true,
        ignoringBatteryOptimizations = true,
        usageAccessGranted = true,
        rootGranted = true,
        databaseVersion = 26,
        conversationCount = 3,
        messageCount = 42,
        crashCount = 0,
        memoryAutoCompactEnabled = true,
        memoryHotBytes = 12_345L,
        memoryArchiveBytes = 2_048L,
        sharedFolderCount = 1,
    )

    @Test
    fun readySnapshotReportsAllSectionsAndNoProblems() {
        val state = buildFeatureSelfCheckState(readySnapshot())

        assertEquals(3, state.sections.size)
        assertEquals(listOf(7, 4, 9), state.sections.map { it.items.size })
        assertEquals(20, state.totalCount)
        assertEquals(0, state.problemCount)
        assertTrue(state.allReady)
        assertTrue(state.sections.flatMap { it.items }.all { it.state != FeatureSelfCheckState.Missing })
    }

    @Test
    fun missingPermissionsAreCountedWithRepairActions() {
        val state = buildFeatureSelfCheckState(readySnapshot().copy(
            overlayGranted = false,
            notificationsEnabled = false,
            notificationHistoryEnabled = false,
            accessibilityEnabled = false,
            ignoringBatteryOptimizations = false,
            usageAccessGranted = false,
            rootGranted = false,
        ))
        val byId = state.sections.flatMap { it.items }.associateBy { it.id }

        assertEquals(7, state.problemCount)
        assertFalse(state.allReady)
        assertEquals(FeatureSelfCheckAction.Overlay, byId.getValue("overlay").action)
        assertEquals(FeatureSelfCheckAction.Notifications, byId.getValue("notifications").action)
        assertEquals(FeatureSelfCheckAction.NotificationHistory, byId.getValue("notification_history").action)
        assertEquals(FeatureSelfCheckAction.Accessibility, byId.getValue("accessibility").action)
        assertEquals(FeatureSelfCheckAction.BatteryOptimization, byId.getValue("background").action)
        assertEquals(FeatureSelfCheckAction.UsageAccess, byId.getValue("usage_access").action)
        assertEquals(FeatureSelfCheckAction.SystemEnhance, byId.getValue("root").action)
        assertTrue(byId.getValue("overlay").state == FeatureSelfCheckState.Missing)
    }

    @Test
    fun databaseMustMatchExpectedSchemaVersion() {
        val mismatch = buildFeatureSelfCheckState(readySnapshot().copy(databaseVersion = 25))
        val mismatchItem = mismatch.sections.flatMap { it.items }.first { it.id == "database" }
        assertEquals(FeatureSelfCheckState.Missing, mismatchItem.state)
        assertEquals(listOf(25, 26, 3, 42), mismatchItem.detailArgs)

        val unavailable = buildFeatureSelfCheckState(readySnapshot().copy(databaseVersion = null))
        val unavailableItem = unavailable.sections.flatMap { it.items }.first { it.id == "database" }
        assertEquals(FeatureSelfCheckState.Missing, unavailableItem.state)
        assertTrue(unavailableItem.detailArgs.isEmpty())
    }

    @Test
    fun optionalSettingsAndStorageAreNotCountedAsProblems() {
        val state = buildFeatureSelfCheckState(readySnapshot().copy(
            memoryAutoCompactEnabled = false,
            crashCount = 2,
            sharedFolderCount = 0,
        ))
        val byId = state.sections.flatMap { it.items }.associateBy { it.id }

        assertEquals(0, state.problemCount)
        assertTrue(state.allReady)
        assertEquals(FeatureSelfCheckState.Ok, byId.getValue("memory").state)
        assertEquals(FeatureSelfCheckState.Ok, byId.getValue("shared_folders").state)
        assertEquals(FeatureSelfCheckState.Ok, byId.getValue("crash").state)
        assertEquals(listOf(2), byId.getValue("crash").detailArgs)
        assertNull(byId.getValue("memory").action)
    }

    @Test
    fun unreadableMemorySettingsBecomeMissing() {
        val state = buildFeatureSelfCheckState(readySnapshot().copy(memoryAutoCompactEnabled = null))
        val item = state.sections.flatMap { it.items }.first { it.id == "memory" }
        assertEquals(FeatureSelfCheckState.Missing, item.state)
        assertEquals(1, state.problemCount)
    }

    @Test
    fun memoryDetailsFormatHotAndColdSizes() {
        val state = buildFeatureSelfCheckState(readySnapshot())
        val item = state.sections.flatMap { it.items }.first { it.id == "memory" }
        assertEquals(listOf("12.1 KB", "2.0 KB"), item.detailArgs)
    }

    @Test
    fun byteFormattingUsesReadableUnits() {
        assertEquals("0 B", formatFeatureSelfCheckBytes(0L))
        assertEquals("512 B", formatFeatureSelfCheckBytes(512L))
        assertEquals("1.0 KB", formatFeatureSelfCheckBytes(1024L))
        assertEquals("48.0 KB", formatFeatureSelfCheckBytes(48L * 1024L))
        assertEquals("1.50 MB", formatFeatureSelfCheckBytes(1024L * 1024L * 3 / 2))
        assertEquals("0 B", formatFeatureSelfCheckBytes(-5L))
    }
}
