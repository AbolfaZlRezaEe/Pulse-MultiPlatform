package org.abolestan.pulse.store

import okio.Path

interface SessionLock {
    fun acquire(file: Path): Boolean

    fun isHeldElsewhere(file: Path): Boolean

    fun release(file: Path)
}
