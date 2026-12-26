package org.abolestan.pulse.model.stream

import kotlinx.serialization.Serializable

@Serializable
enum class StreamProtocol(val title: String) {
    SERVER_SENT_EVENTS("Server-Sent Events"),
    WEB_SOCKET("WebSocket"),
    SOCKET_IO("Socket.IO"),
    MQTT("MQTT"),
}
