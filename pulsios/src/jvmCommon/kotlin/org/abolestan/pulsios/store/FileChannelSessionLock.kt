package org.abolestan.pulsios.store

import okio.Path
import java.io.RandomAccessFile
import java.nio.channels.FileLock

internal class FileChannelSessionLock : SessionLock {
    private val locks = mutableMapOf<Path, Pair<RandomAccessFile, FileLock>>()

    override fun acquire(file: Path): Boolean {
        val handle = RandomAccessFile(file.toFile(), "rw")
        val lock = runCatching { handle.channel.tryLock() }.getOrNull()
        if (lock == null) {
            handle.close()
            return false
        }
        locks[file] = handle to lock
        return true
    }

    override fun isHeldElsewhere(file: Path): Boolean {
        if (file in locks || !file.toFile().exists()) return false
        return runCatching {
            RandomAccessFile(file.toFile(), "rw").use { handle ->
                val lock = handle.channel.tryLock() ?: return@use true
                lock.release()
                false
            }
        }.getOrDefault(true)
    }

    override fun release(file: Path) {
        locks.remove(file)?.let { (handle, lock) ->
            runCatching { lock.release() }
            handle.close()
        }
    }
}
