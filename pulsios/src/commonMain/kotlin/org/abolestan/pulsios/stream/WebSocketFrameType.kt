package org.abolestan.pulsios.stream

/** WebSocket frame types with their opcodes. */
enum class WebSocketFrameType(val opcode: Int) {
    TEXT(1),
    BINARY(2),
    CLOSE(8),
    PING(9),
    PONG(10),
}
