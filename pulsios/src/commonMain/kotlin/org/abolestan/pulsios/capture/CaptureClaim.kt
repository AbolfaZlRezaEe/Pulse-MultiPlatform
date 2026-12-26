package org.abolestan.pulsios.capture

import org.abolestan.pulsios.InternalPulsiosApi

/** A request that a lower layer may take over. See [CaptureClaims]. */
@InternalPulsiosApi
class CaptureClaim internal constructor(
    val id: String,
    internal val key: String,
)
