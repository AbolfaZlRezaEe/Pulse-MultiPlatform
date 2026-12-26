package org.abolestan.pulsios.store

import okio.Path
import platform.posix.F_OK
import platform.posix.LOCK_EX
import platform.posix.LOCK_NB
import platform.posix.LOCK_UN
import platform.posix.O_CREAT
import platform.posix.O_RDWR
import platform.posix.S_IRUSR
import platform.posix.S_IWUSR
import platform.posix.access
import platform.posix.close
import platform.posix.flock
import platform.posix.open

internal class PosixSessionLock : SessionLock {
    private val descriptors = mutableMapOf<Path, Int>()

    override fun acquire(file: Path): Boolean {
        val descriptor = openDescriptor(file)
        if (descriptor < 0) return false
        if (flock(descriptor, LOCK_EX or LOCK_NB) != 0) {
            close(descriptor)
            return false
        }
        descriptors[file] = descriptor
        return true
    }

    override fun isHeldElsewhere(file: Path): Boolean {
        if (file in descriptors || access(file.toString(), F_OK) != 0) return false
        val descriptor = openDescriptor(file)
        if (descriptor < 0) return true
        val isHeld = flock(descriptor, LOCK_EX or LOCK_NB) != 0
        if (!isHeld) flock(descriptor, LOCK_UN)
        close(descriptor)
        return isHeld
    }

    override fun release(file: Path) {
        descriptors.remove(file)?.let {
            flock(it, LOCK_UN)
            close(it)
        }
    }

    private fun openDescriptor(file: Path): Int = open(file.toString(), O_CREAT or O_RDWR, S_IRUSR or S_IWUSR)
}
