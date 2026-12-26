package org.abolestan.pulsios.stream

import org.abolestan.pulsios.InternalPulsiosApi

/** WebSocket frame types with their opcodes. */
@InternalPulsiosApi
enum class WebSocketFrameType(val opcode: Int) {
    TEXT(1),
    BINARY(2),
    CLOSE(8),
    PING(9),
    PONG(10),
}
