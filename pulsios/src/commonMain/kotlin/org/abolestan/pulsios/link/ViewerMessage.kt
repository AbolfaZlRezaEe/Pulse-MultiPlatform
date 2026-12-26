package org.abolestan.pulsios.link

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.stream.StreamEventRecord

@Serializable
internal sealed class ViewerMessage {
    @Serializable
    @SerialName("introduce")
    data class Introduce(
        val deviceId: String,
        val platform: String,
        val session: SessionRecord,
    ) : ViewerMessage()

    @Serializable
    @SerialName("confirm")
    data object Confirm : ViewerMessage()

    @Serializable
    @SerialName("unpair")
    data object Unpair : ViewerMessage()

    @Serializable
    @SerialName("have")
    data class Have(
        val taskIds: List<String>,
        val messageIds: List<String>,
    ) : ViewerMessage()

    @Serializable
    @SerialName("task")
    data class Task(val task: NetworkTaskRecord) : ViewerMessage()

    @Serializable
    @SerialName("message")
    data class Message(val message: LogMessageRecord) : ViewerMessage()

    @Serializable
    @SerialName("body")
    data class Body(
        val fileName: String,
        val data: String,
    ) : ViewerMessage()

    @Serializable
    @SerialName("events")
    data class Events(
        val taskId: String,
        val events: List<StreamEventRecord>,
    ) : ViewerMessage()

    @Serializable
    @SerialName("ping")
    data object Ping : ViewerMessage()

    @Serializable
    @SerialName("pong")
    data object Pong : ViewerMessage()
}
