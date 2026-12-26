package org.abolestan.pulsios.stream

import org.abolestan.pulsios.InternalPulsiosApi
import org.abolestan.pulsios.model.stream.StreamDirection

/** A WebSocket frame before it is stored. */
@InternalPulsiosApi
class WebSocketMessage(
    val type: WebSocketFrameType,
    val direction: StreamDirection,
    val payload: ByteArray = ByteArray(0),
    val size: Long = payload.size.toLong(),
) {
    val isTruncated: Boolean
        get() = size > payload.size
}
