package org.abolestan.pulse.stream

import org.abolestan.pulse.model.stream.StreamDirection

class WebSocketMessage(
    val type: WebSocketFrameType,
    val direction: StreamDirection,
    val payload: ByteArray = ByteArray(0),
    val size: Long = payload.size.toLong(),
) {
    val isTruncated: Boolean
        get() = size > payload.size
}
