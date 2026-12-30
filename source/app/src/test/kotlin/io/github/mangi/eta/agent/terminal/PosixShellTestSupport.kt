package io.github.mangi.eta.agent.terminal

import java.io.IOException
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.Assume.assumeTrue

/** Shell integration tests require a host POSIX environment, including executable scripts. */
internal fun requirePosixTestHost() {
    val available = try {
        val process = ProcessBuilder("sh", "-c", "exit 0").start()
        try {
            process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    } catch (_: IOException) {
        false
    }
    assumeTrue("POSIX sh is required", available)
}

/** MSYS PATH entries cannot contain a Windows drive colon. */
internal fun File.posixTestPath(): String {
    val path = absoluteFile.invariantSeparatorsPath
    return if (File.separatorChar == '\\' && path.length > 2 && path[1] == ':') {
        "/${path[0].lowercaseChar()}${path.substring(2)}"
    } else path
}

/** Git sh does not provide Linux /proc process ownership or native Unix paths. */
internal fun requireLinuxProcessIntegrationHost() {
    assumeTrue("Linux process integration requires /proc and native Unix paths",
        System.getProperty("os.name").orEmpty().startsWith("Linux", ignoreCase = true) &&
            File("/proc/self").isDirectory)
    requirePosixTestHost()
}
