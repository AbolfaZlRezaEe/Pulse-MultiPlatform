package org.abolestan.pulsios.model.stream

import kotlinx.serialization.Serializable

@Serializable
enum class StreamDirection(val symbol: String) {
    SENT("↑"),
    RECEIVED("↓"),
    LOCAL("•"),
}
