package io.github.mangi.eta.test

import android.util.AtomicFile
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements

/** Android rename replaces an existing file; Windows File.renameTo does not. */
@Implements(AtomicFile::class, minSdk = 30)
class HostAtomicFileShadow {
    companion object {
        @JvmStatic
        @Implementation
        fun rename(source: File, target: File) {
            if (target.isDirectory) check(target.delete()) { "Cannot delete directory $target" }
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
