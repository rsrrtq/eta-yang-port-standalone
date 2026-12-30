package io.github.mangi.eta.core

import android.content.Context
import android.os.Build
import android.util.AtomicFile
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** Private, bounded crash records. Captures exception types and stack frames, never exception messages or logcat. */
internal object CrashRecorder {
    const val MAX_KEPT = 10
    private const val RETENTION_DAYS = 7
    private const val DIRECTORY = "crash"
    private const val MAX_RECORD_CHARS = 64 * 1024
    private const val MAX_FRAMES_PER_CAUSE = 96
    private const val MAX_CAUSE_DEPTH = 8
    private val sequence = AtomicLong()

    @Volatile private var installed = false

    @Synchronized
    fun install(context: Context) {
        if (installed) return
        val applicationContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { capture(applicationContext, thread, error) }
            previous?.uncaughtException(thread, error)
        }
        installed = true
    }

    fun directory(context: Context): File = File(context.applicationContext.filesDir, DIRECTORY)

    fun records(context: Context): List<File> =
        directory(context).listFiles { file -> file.isFile && file.name.startsWith("crash-") && file.extension == "txt" }
            ?.sortedByDescending(File::lastModified)
            .orEmpty()

    fun latest(context: Context): File? = records(context).firstOrNull()

    fun clear(context: Context) {
        directory(context).listFiles()?.forEach { runCatching { it.delete() } }
    }

    /** Saves a minimal record atomically and prunes older records. Throwable messages are intentionally omitted. */
    fun capture(context: Context, thread: Thread, error: Throwable): File {
        val dir = directory(context).apply { check(isDirectory || mkdirs()) { "Cannot create crash record directory" } }
        val id = sequence.incrementAndGet()
        val stamp = System.currentTimeMillis()
        val target = File(dir, "crash-$stamp-$id.txt")
        val atomicFile = AtomicFile(target)
        val bytes = report(context, thread, error).take(MAX_RECORD_CHARS).toByteArray(Charsets.UTF_8)
        val output = atomicFile.startWrite()
        try {
            output.write(bytes)
            atomicFile.finishWrite(output)
        } catch (failure: Throwable) {
            atomicFile.failWrite(output)
            throw failure
        }
        prune(dir)
        return target
    }

    private fun prune(dir: File) {
        val cutoff = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(RETENTION_DAYS.toLong())
        dir.listFiles { file -> file.isFile && file.name.startsWith("crash-") && file.extension == "txt" }
            ?.sortedByDescending(File::lastModified)
            .orEmpty()
            .filterIndexed { index, file -> index >= MAX_KEPT || file.lastModified() < cutoff }
            .forEach { runCatching { it.delete() } }
    }

    private fun report(context: Context, thread: Thread, error: Throwable): String = buildString {
        append("thread=").append(thread.name.take(120)).append('\n')
        append("time_epoch_ms=").append(System.currentTimeMillis()).append('\n')
        append("package=").append(context.packageName).append('\n')
        append("version=").append(runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("unknown")).append('\n')
        append("android_release=").append(Build.VERSION.RELEASE).append('\n')
        append("sdk=").append(Build.VERSION.SDK_INT).append('\n')
        append("device=").append(Build.MANUFACTURER).append('/').append(Build.MODEL).append('\n')
        var current: Throwable? = error
        val seen = HashSet<Throwable>()
        var depth = 0
        while (current != null && depth < MAX_CAUSE_DEPTH && seen.add(current)) {
            append("\nexception[").append(depth).append("]=").append(current.javaClass.name).append('\n')
            current.stackTrace.take(MAX_FRAMES_PER_CAUSE).forEach { frame ->
                append("  at ").append(frame.className).append('.').append(frame.methodName)
                    .append('(').append(frame.fileName ?: "Unknown Source")
                    .append(if (frame.lineNumber >= 0) ":${frame.lineNumber}" else "").append(")\n")
            }
            current = current.cause
            depth++
        }
    }
}
