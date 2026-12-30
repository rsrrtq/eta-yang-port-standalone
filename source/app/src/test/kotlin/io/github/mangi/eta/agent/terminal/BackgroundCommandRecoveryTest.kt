package io.github.mangi.eta.agent.terminal

import io.github.mangi.eta.core.AgentLogger
import java.io.File
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackgroundCommandRecoveryTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun exitReceiptsRequireOneValidShellStatus() {
        assertEquals(0, parseCommandExitReceipt("0\n"))
        assertEquals(7, parseCommandExitReceipt("7\n"))
        assertEquals(255, parseCommandExitReceipt("255"))
        listOf("", "DONE", "0\nDONE", "0\n7", "-1", "256", "exit=0", " 0\n", "0 \n", "0\n\n", "0000").forEach {
            assertNull(it, parseCommandExitReceipt(it))
        }
    }

    @Test fun androidTreeLauncherExecsWithVerifiableOwnershipAndWaitsForRealExit() {
        requireLinuxProcessIntegrationHost()
        val supervisor = ShellProcessSupervisor(androidRuntime = { true }, rootAvailable = { false })
        val process = requireNotNull(supervisor.startShellProcess("user", "sleep 0.3; exit 7", false))
        try {
            val owner = requireNotNull(supervisor.ownershipOf(process))
            assertFalse(owner.isolatedGroup)
            val proof = File("/proc/${owner.pid}/environ").readBytes().decodeToString().split('\u0000')
            assertTrue(proof.contains("$ETA_PROCESS_OWNER_ENV=${owner.token}"))
            assertTrue(process.waitFor(5, TimeUnit.SECONDS))
            assertEquals(7, process.exitValue())
        } finally {
            supervisor.terminateAndReap(process)
            supervisor.unregisterProcess(process)
        }
    }

    @Test fun retainedProcessCannotBeCompletedByAnOwnershipProbe() {
        requireLinuxProcessIntegrationHost()
        val records = File(temporary.root, "tasks.json")
        val supervisor = DetachedTaskSupervisor(NoopLogger, records,
            daemonDir = File(temporary.root, "logs").path, rootAvailable = { false },
            oneShotSupervisor = ShellProcessSupervisor(androidRuntime = { true }, rootAvailable = { false }))
        val started = supervisor.start("sleep 0.5; printf 'END'; exit 7", temporary.root.path,
            "user", TerminalEnvironment.ANDROID, commandTask = true) as DaemonStartResult.Started
        try {
            // A stale/mismatched persisted token must never beat the still-retained Process waiter.
            val array = JSONArray(records.readText())
            array.getJSONObject(0).put("token", "deliberately-stale")
            records.writeText(array.toString())
            assertTrue(supervisor.list().single().running)
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (supervisor.findTask(started.task.id)?.completedAt == null && System.nanoTime() < deadline) Thread.sleep(10)
            val completed = requireNotNull(supervisor.findTask(started.task.id))
            assertEquals(7, completed.exitCode)
            assertEquals("failed", completed.commandStatus)
            assertEquals("END", supervisor.readLogs(completed.id).text)
        } finally { supervisor.stopCommand(started.task.id) }
    }

    @Test fun restoredInterruptedOutcomeRequiresExitReceiptAndDoesNotOverrideExplicitStop() {
        requireLinuxProcessIntegrationHost()
        val records = File(temporary.root, "tasks.json")
        val log = File(temporary.root, "job_recovery.log").apply { writeText("END\n") }
        val original = DetachedTask("job_recovery", 4_000_000_000L, "old-token", "fake", "/", "user",
            TerminalEnvironment.ANDROID, log.path, 1, commandTask = true, completedAt = 2,
            endReason = "interrupted", completionNotified = true)
        fun persist(task: DetachedTask) { records.writeText(JSONArray().put(task.toRecordJson()).toString()) }
        val supervisor = DetachedTaskSupervisor(NoopLogger, records, rootAvailable = { false })
        persist(original)
        assertEquals("interrupted", supervisor.list().single().task.commandStatus)
        assertNull(supervisor.findTask(original.id)?.exitCode)
        val receipt = File(temporary.root, "job_recovery.exit").apply { writeText("0\n") }
        val recovered = supervisor.list().single().task
        assertEquals("completed", recovered.commandStatus)
        assertEquals(0, recovered.exitCode)
        assertFalse(recovered.completionNotified)
        persist(original.copy(endReason = "stopped"))
        assertEquals("stopped", supervisor.list().single().task.commandStatus)
        persist(original.copy(endReason = "timed_out"))
        assertEquals("timed_out", supervisor.list().single().task.commandStatus)
        persist(original.copy(completedAt = null, endReason = null))
        receipt.writeText("7\n")
        val failed = supervisor.list().single().task
        assertEquals("failed", failed.commandStatus)
        assertEquals(7, failed.exitCode)
        persist(original)
        receipt.writeText("END\n")
        assertEquals("interrupted", supervisor.list().single().task.commandStatus)
    }

    private object NoopLogger : AgentLogger {
        override fun debug(message: () -> String) = Unit
        override fun info(message: String) = Unit
        override fun warn(message: String) = Unit
        override fun error(message: String, throwable: Throwable?) = Unit
    }
}
