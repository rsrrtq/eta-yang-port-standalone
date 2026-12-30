package io.github.mangi.eta.agent.model

import java.util.concurrent.CountDownLatch
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentToolGateTest {
    @Test
    fun classifiesReadOnlyWaitingAndOrchestrationToolsAsConcurrent() {
        val concurrent = listOf(
            "read_file",
            "read_image",
            "get_clipboard",
            "get_current_context",
            "search_apps",
            "observe_screen",
            "memory_get",
            "skills_list",
            "skills_list_curated",
            "skills_read",
            "skills_read_resource",
            "skills_inspect_github",
            "web_search",
            "fetch_url",
            "wait",
            "wait_for_text",
            "wait_for_package",
            "subagent",
        )
        concurrent.forEach { name ->
            assertFalse("$name should not take the exclusive gate", AgentToolGate.requiresGate(name))
        }

        val exclusive = listOf(
            "write_file",
            "edit_file",
            "tap",
            "type_text",
            "launch_app",
            "terminal",
            "set_clipboard",
            "memory_write",
            "skills_install_from_github",
            "browser_use",
            "present_to_user",
            "release_gui",
            "",
            "   ",
        )
        exclusive.forEach { name ->
            assertTrue("$name should take the exclusive gate", AgentToolGate.requiresGate(name))
        }
    }

    @Test
    fun mutatingToolsNeverOverlapAcrossThreads() {
        val executor = Executors.newFixedThreadPool(2)
        try {
            val firstEntered = CountDownLatch(1)
            val secondEntered = CountDownLatch(1)
            val releaseFirst = CountDownLatch(1)
            val active = AtomicInteger(0)
            val maxActive = AtomicInteger(0)
            val bothRan = CountDownLatch(2)

            val first = executor.submit {
                AgentToolGate.withGate("tap") {
                    enter(active, maxActive)
                    firstEntered.countDown()
                    assertTrue(releaseFirst.await(2, TimeUnit.SECONDS))
                    active.decrementAndGet()
                }
                bothRan.countDown()
            }
            assertTrue(firstEntered.await(2, TimeUnit.SECONDS))

            val second = executor.submit {
                AgentToolGate.withGate("type_text") {
                    enter(active, maxActive)
                    secondEntered.countDown()
                    active.decrementAndGet()
                }
                bothRan.countDown()
            }
            // The second call marks entry only if it actually got past the gate.
            assertFalse(secondEntered.await(150, TimeUnit.MILLISECONDS))
            releaseFirst.countDown()
            assertTrue(bothRan.await(2, TimeUnit.SECONDS))
            first.get(2, TimeUnit.SECONDS)
            second.get(2, TimeUnit.SECONDS)
            assertEquals(1, maxActive.get())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun concurrentToolsRunInParallel() {
        val executor = Executors.newFixedThreadPool(2)
        try {
            val barrier = CyclicBarrier(2)
            val active = AtomicInteger(0)
            val maxActive = AtomicInteger(0)
            val tasks = listOf("read_file", "subagent").map { name ->
                executor.submit {
                    AgentToolGate.withGate(name) {
                        enter(active, maxActive)
                        try {
                            // Both calls must be inside the block together or the barrier times out.
                            barrier.await(2, TimeUnit.SECONDS)
                        } finally {
                            active.decrementAndGet()
                        }
                    }
                }
            }
            tasks.forEach { it.get(3, TimeUnit.SECONDS) }
            assertEquals(2, maxActive.get())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun nestedGateCallsOnTheSameThreadDoNotDeadlock() {
        val completed = AtomicBoolean(false)
        AgentToolGate.withGate("tap") {
            AgentToolGate.withGate("type_text") {
                completed.set(true)
            }
        }
        assertTrue(completed.get())
    }

    private fun enter(active: AtomicInteger, maxActive: AtomicInteger) {
        val now = active.incrementAndGet()
        maxActive.accumulateAndGet(now, Math::max)
    }
}
