package org.abolestan.pulsios.store

import okio.Path

interface SessionLock {
    fun acquire(file: Path): Boolean

    fun isHeldElsewhere(file: Path): Boolean

    fun release(file: Path)
}
