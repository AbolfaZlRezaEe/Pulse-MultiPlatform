package org.abolestan.pulsios.model.stream

import kotlinx.serialization.Serializable

/** The type of a stream event. */
@Serializable
enum class StreamEventKind(val title: String) {
    OPEN("Open"),
    MESSAGE("Message"),
    EVENT("Event"),
    ACKNOWLEDGEMENT("Acknowledgement"),
    ATTACHMENT("Attachment"),
    CONNECT("Connect"),
    CONNECT_ACKNOWLEDGEMENT("Connect Acknowledgement"),
    CONNECT_ERROR("Connect Error"),
    SUBSCRIBE("Subscribe"),
    UNSUBSCRIBE("Unsubscribe"),
    PUBLISH("Publish"),
    PING("Ping"),
    PONG("Pong"),
    COMMENT("Comment"),
    UPGRADE("Upgrade"),
    DISCONNECT("Disconnect"),
    CLOSE("Close"),
    ERROR("Error"),
}
