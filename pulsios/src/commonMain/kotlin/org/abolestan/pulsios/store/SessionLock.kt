package org.abolestan.pulsios.store

import okio.Path

/** Marks the sessions that a running process is writing. */
interface SessionLock {
    fun acquire(file: Path): Boolean

    fun isHeldElsewhere(file: Path): Boolean

    fun release(file: Path)
}
