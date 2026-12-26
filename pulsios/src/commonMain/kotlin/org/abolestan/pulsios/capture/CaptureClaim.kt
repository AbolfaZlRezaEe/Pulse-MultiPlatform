package org.abolestan.pulsios.capture

/** A request that a lower layer may take over. See [CaptureClaims]. */
class CaptureClaim internal constructor(
    val id: String,
    internal val key: String,
)
