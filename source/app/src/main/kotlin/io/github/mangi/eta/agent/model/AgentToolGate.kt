package io.github.mangi.eta.agent.model

import io.github.mangi.eta.agent.subagent.AgentSubagentToolCatalog
import java.util.concurrent.locks.ReentrantLock

/**
 * 多会话并发时的工具串行闸门。
 *
 * 手机只有一块屏幕、一个终端环境、一套文件系统：两个会话同时点界面或跑命令会互相抢。
 * 会改变手机或系统状态的工具在这里全局排队（公平锁，先到先得），纯读取、等待与网络查询仍可并发。
 * 子代理调用本身不占闸门；子代理循环内的工具调用会各自经过这里排队。
 */
internal object AgentToolGate {
    private val lock = ReentrantLock(true)

    /** 纯只读/只等待工具：不改变手机、终端或文件状态，可以并发执行。 */
    private val readOnlyTools = setOf(
        "read_file",
        "stat_file",
        "list_directory",
        "glob_files",
        "grep_files",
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
    )

    /** 只读类工具的前缀：查询、读取类一律放行。 */
    private val readOnlyPrefixes = listOf(
        "get_",
        "search_",
        "recent_",
        "read_",
        "list_",
        "memory_get",
        "skills_list",
        "skills_read",
        "observe_",
    )

    /** 负责编排并启动子循环的工具；真正的设备操作在子循环内逐个过闸。 */
    private val orchestrationTools = setOf(AgentSubagentToolCatalog.TOOL_NAME)

    /** 这个工具是否需要独占（会动手机/系统状态）。 */
    fun requiresGate(toolName: String): Boolean {
        val name = toolName.trim()
        if (name.isEmpty()) return true
        if (name in readOnlyTools || name in orchestrationTools) return false
        return readOnlyPrefixes.none { name.startsWith(it) }
    }

    /** 需要独占的工具排队执行；只读与编排工具直接放行。 */
    fun <T> withGate(toolName: String, block: () -> T): T {
        if (!requiresGate(toolName)) return block()
        lock.lock()
        return try {
            block()
        } finally {
            lock.unlock()
        }
    }
}
