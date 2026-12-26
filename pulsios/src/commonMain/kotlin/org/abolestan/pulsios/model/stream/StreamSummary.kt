package org.abolestan.pulsios.model.stream

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Counters of a stream. [droppedCount] events were removed to respect the limits, and [isRemoved] is `true` when the
 * events were deleted to free space.
 */
@Immutable
@Serializable
data class StreamSummary(
    val protocol: StreamProtocol,
    val eventCount: Long = 0,
    val sentCount: Long = 0,
    val receivedCount: Long = 0,
    val sentBytes: Long = 0,
    val receivedBytes: Long = 0,
    val droppedCount: Long = 0,
    val isRemoved: Boolean = false,
) {
    fun adding(event: StreamEventRecord): StreamSummary = copy(
        eventCount = eventCount + 1,
        sentCount = sentCount + if (event.direction == StreamDirection.SENT) 1 else 0,
        receivedCount = receivedCount + if (event.direction == StreamDirection.RECEIVED) 1 else 0,
        sentBytes = sentBytes + if (event.direction == StreamDirection.SENT) event.size else 0,
        receivedBytes = receivedBytes + if (event.direction == StreamDirection.RECEIVED) event.size else 0,
    )
}
