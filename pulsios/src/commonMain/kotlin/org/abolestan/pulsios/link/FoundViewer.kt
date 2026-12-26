package org.abolestan.pulsios.link

import org.abolestan.pulsios.remote.RemoteServer
import kotlin.time.TimeSource

internal data class FoundViewer(
    val id: String,
    val name: String,
    val server: RemoteServer,
    val seenAt: TimeSource.Monotonic.ValueTimeMark,
)
