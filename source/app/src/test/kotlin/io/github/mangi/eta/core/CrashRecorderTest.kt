package io.github.mangi.eta.core

import android.content.Context
import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [27], application = Application::class)
class CrashRecorderTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        CrashRecorder.clear(context)
    }

    @Test
    fun captureKeepsStackWithoutExceptionMessage() {
        val file = CrashRecorder.capture(context, Thread.currentThread(), IllegalStateException("PRIVATE_SENTINEL"))
        val contents = file.readText()

        assertTrue(file.isFile)
        assertTrue(contents.contains("java.lang.IllegalStateException"))
        assertTrue(contents.contains("sdk=27"))
        assertFalse(contents.contains("PRIVATE_SENTINEL"))
        assertFalse(contents.contains("=== 日志尾部 ==="))
    }

    @Test
    fun capturePrunesOldestRecordsToConfiguredLimit() {
        repeat(CrashRecorder.MAX_KEPT + 3) { index ->
            CrashRecorder.capture(context, Thread.currentThread(), RuntimeException("secret-$index"))
        }

        val files = CrashRecorder.records(context)
        assertEquals(CrashRecorder.MAX_KEPT, files.size)
        assertEquals(files.sortedByDescending { it.lastModified() }, files)
    }

    @Test
    fun capturePrunesRecordsOlderThanSevenDays() {
        val dir = CrashRecorder.directory(context).apply { mkdirs() }
        val old = java.io.File(dir, "crash-1-1.txt").apply {
            writeText("old record")
            setLastModified(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(8))
        }
        val recent = java.io.File(dir, "crash-2-2.txt").apply {
            writeText("recent record")
            setLastModified(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(2))
        }

        CrashRecorder.capture(context, Thread.currentThread(), RuntimeException("current"))

        assertFalse(old.exists())
        assertTrue(recent.exists())
    }
}
