package org.abolestan.pulsios.model.stream

import kotlinx.serialization.Serializable

/** Who produced a stream event. */
@Serializable
enum class StreamDirection(val symbol: String) {
    SENT("↑"),
    RECEIVED("↓"),
    LOCAL("•"),
}
