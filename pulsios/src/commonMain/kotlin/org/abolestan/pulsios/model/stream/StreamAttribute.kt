package org.abolestan.pulsios.model.stream

import kotlinx.serialization.Serializable

@Serializable
enum class StreamAttribute(val title: String) {
    ID("ID"),
    RETRY("Retry"),
    NAMESPACE("Namespace"),
    ACKNOWLEDGEMENT_ID("Ack ID"),
    ATTACHMENTS("Attachments"),
    QOS("QoS"),
    RETAINED("Retained"),
    CLIENT_ID("Client ID"),
    CLEAN_SESSION("Clean Session"),
    KEEP_ALIVE("Keep Alive"),
    SESSION_PRESENT("Session Present"),
    CLOSE_CODE("Code"),
    REASON("Reason"),
}
