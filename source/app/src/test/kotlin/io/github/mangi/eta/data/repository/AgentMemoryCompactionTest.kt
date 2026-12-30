package io.github.mangi.eta.data.repository

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [io.github.mangi.eta.test.HostAtomicFileShadow::class])
class AgentMemoryCompactionTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun smallMemoryIsNotCompactedAndArchiveStaysEmpty() {
        val store = store()
        val content = "# 核心记忆\n## 2026-01-01 项目\n- " + "x".repeat(200)

        val snapshot = store.replaceAll(content)

        assertEquals(content, snapshot.content)
        assertEquals("", store.archiveSnapshot().content)
    }

    @Test
    fun oversizedMemoryMovesOldestBodiesToArchiveAndSearchFallsBackToColdZone() {
        val store = store()
        val content = buildString {
            append("# 核心记忆\n")
            append("## 环境包与构建\n")
            append("- protected baseline ").append("p".repeat(15_000)).append('\n')
            append("## 2026-01-01 旧项目一\n")
            append("- MARKER_OLD_ONE ").append("a".repeat(30_000)).append('\n')
            append("## 2026-01-02 旧项目二\n")
            append("- MARKER_OLD_TWO ").append("b".repeat(30_000)).append('\n')
        }
        assertTrue(content.toByteArray(Charsets.UTF_8).size > AgentMemoryStore.MAX_HOT_BYTES)

        val snapshot = store.replaceAll(content)
        val hot = snapshot.content
        val archive = store.archiveSnapshot().content

        assertTrue(hot.toByteArray(Charsets.UTF_8).size <= AgentMemoryStore.TARGET_HOT_BYTES)
        assertTrue(hot.contains("## 环境包与构建"))
        assertTrue(hot.contains("## 2026-01-01 旧项目一"))
        assertTrue(hot.contains("## 2026-01-02 旧项目二"))
        assertFalse(hot.contains("MARKER_OLD_ONE"))
        assertFalse(hot.contains("MARKER_OLD_TWO"))
        assertTrue(hot.contains("正文已归档"))
        assertTrue(archive.contains("MARKER_OLD_ONE"))
        assertTrue(archive.contains("MARKER_OLD_TWO"))
        assertEquals(archive, store.archiveSnapshot().content)

        // Hot zone misses the moved marker; search reaches the cold archive.
        val cold = store.read(query = "MARKER_OLD_ONE", maxChars = AgentMemoryStore.MAX_READ_CHARS)
        assertEquals(1, cold.matchedLines)
        assertTrue(cold.content.contains(AgentMemoryStore.ARCHIVE_FILE_NAME))
        assertTrue(cold.content.contains("A"))
        assertTrue(cold.content.contains("MARKER_OLD_ONE"))
        assertFalse(cold.content.contains("MARKER_OLD_TWO"))
    }

    @Test
    fun protectedSectionKeepsHeadingAndSummaryWhenItsBodyIsMoved() {
        val store = store()
        val content = buildString {
            append("## 2026-01-01 旧项目\n")
            append("- OLD_MARKER ").append("o".repeat(6_000)).append('\n')
            append("## 环境包与构建\n")
            append("环境包说明摘要行\n")
            append("- PROTECTED_MARKER ").append("p".repeat(60_000)).append('\n')
        }
        assertTrue(content.toByteArray(Charsets.UTF_8).size > AgentMemoryStore.MAX_HOT_BYTES)

        val hot = store.replaceAll(content).content
        val archive = store.archiveSnapshot().content

        assertTrue(hot.contains("## 环境包与构建"))
        assertTrue(hot.contains("环境包说明摘要行"))
        assertFalse(hot.contains("PROTECTED_MARKER"))
        assertTrue(archive.contains("PROTECTED_MARKER"))
        assertTrue(archive.contains("OLD_MARKER"))
    }

    @Test
    fun autoCompactionCanBeDisabledAndReEnabled() {
        val store = store()
        val content = buildString {
            repeat(3) { index ->
                append("## 2026-02-0${index + 1} 项目$index\n")
                append("- MARKER_$index ").append("z".repeat(20_000)).append('\n')
            }
        }

        store.setAutoCompactEnabled(false)
        val uncompacted = store.replaceAll(content)
        assertEquals(content, uncompacted.content)
        assertEquals("", store.archiveSnapshot().content)

        store.setAutoCompactEnabled(true)
        val compacted = store.replaceAll(content)
        assertTrue(compacted.byteSize < uncompacted.byteSize)
        assertTrue(compacted.content.contains("正文已归档"))
        assertTrue(
            "archive=" + store.archiveSnapshot().content.take(200) +
                " hot=" + compacted.content.take(200),
            store.archiveSnapshot().content.contains("MARKER_0"),
        )
    }

    @Test
    fun compactOnStartupConvergesAnExistingOversizedFile() {
        val root = temporaryFolder.newFolder()
        val memoryFile = File(root, "memory/MEMORY.md")
        memoryFile.parentFile?.mkdirs()
        val content = buildString {
            repeat(3) { index ->
                append("## 2026-03-0${index + 1} 启动收敛$index\n")
                append("- STARTUP_MARKER_$index ").append("y".repeat(20_000)).append('\n')
            }
        }
        memoryFile.writeText(content)
        val store = AgentMemoryStore(root)

        store.compactOnStartup()

        assertTrue(store.snapshot().byteSize <= AgentMemoryStore.MAX_HOT_BYTES)
        assertTrue(
            "archive=" + store.archiveSnapshot().content.take(200) +
                " hot=" + store.snapshot().content.take(200),
            store.archiveSnapshot().content.contains("STARTUP_MARKER_0"),
        )
        assertFalse(store.snapshot().content.contains("STARTUP_MARKER_0"))
    }

    @Test
    fun legacyArchiveSentinelIsNormalizedAndAppendCompacts() {
        val store = store()
        val legacy = "- 正文已归档到 MEMORY-ARCHIVE.md（检索记忆时自动命中冷区）。"
        val initial = store.replaceAll("## 2026-01-01 项目\n$legacy\n" + "x".repeat(100))
        assertFalse(initial.content.contains(legacy))
        assertTrue(initial.content.contains("- 正文已归档，检索命中冷区。"))

        val appended = store.mutate(
            AgentMemoryMutation.Append(
                revision = initial.revision,
                content = buildString {
                    repeat(3) { index ->
                        append("## 2026-04-0${index + 1} 追加$index\n")
                        append("- APPEND_MARKER_$index ").append("q".repeat(20_000)).append('\n')
                    }
                }.trimEnd('\n'),
            ),
        ) as AgentMemoryWriteResult.Success
        assertTrue(appended.snapshot.byteSize <= AgentMemoryStore.MAX_HOT_BYTES)
        assertTrue(store.archiveSnapshot().content.contains("APPEND_MARKER_0"))
    }

    private fun store(): AgentMemoryStore = AgentMemoryStore(temporaryFolder.newFolder())
}
