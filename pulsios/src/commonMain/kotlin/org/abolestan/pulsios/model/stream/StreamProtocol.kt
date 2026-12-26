package org.abolestan.pulsios.model.stream

import kotlinx.serialization.Serializable

/** The protocol of a stream. */
@Serializable
enum class StreamProtocol(val title: String) {
    SERVER_SENT_EVENTS("Server-Sent Events"),
    WEB_SOCKET("WebSocket"),
    SOCKET_IO("Socket.IO"),
    MQTT("MQTT"),
}
