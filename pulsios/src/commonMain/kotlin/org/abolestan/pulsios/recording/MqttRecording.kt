package org.abolestan.pulsios.recording

import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.stream.StreamEvent

class MqttRecording internal constructor(
    private val stream: StreamRecording?,
) {
    fun connecting(
        clientId: String,
        isCleanSession: Boolean = true,
        keepAliveSeconds: Int = 0,
    ) = record(
        kind = StreamEventKind.CONNECT,
        direction = StreamDirection.SENT,
        attributes = mapOf(
            StreamAttribute.CLIENT_ID to clientId,
            StreamAttribute.CLEAN_SESSION to isCleanSession.toString(),
            StreamAttribute.KEEP_ALIVE to keepAliveSeconds.toString(),
        ),
    )

    fun connected(
        returnCode: Int = 0,
        isSessionPresent: Boolean = false,
    ) = record(
        kind = StreamEventKind.CONNECT_ACKNOWLEDGEMENT,
        direction = StreamDirection.RECEIVED,
        attributes = mapOf(
            StreamAttribute.CLOSE_CODE to returnCode.toString(),
            StreamAttribute.SESSION_PRESENT to isSessionPresent.toString(),
        ),
    )

    fun subscribed(
        topic: String,
        qos: MqttQos = MqttQos.AT_MOST_ONCE,
    ) = record(
        kind = StreamEventKind.SUBSCRIBE,
        direction = StreamDirection.SENT,
        topic = topic,
        attributes = mapOf(StreamAttribute.QOS to qos.ordinal.toString()),
    )

    fun unsubscribed(topic: String) = record(
        kind = StreamEventKind.UNSUBSCRIBE,
        direction = StreamDirection.SENT,
        topic = topic,
    )

    fun published(
        topic: String,
        payload: ByteArray,
        qos: MqttQos = MqttQos.AT_MOST_ONCE,
        isRetained: Boolean = false,
    ) = record(
        kind = StreamEventKind.PUBLISH,
        direction = StreamDirection.SENT,
        topic = topic,
        payload = payload,
        attributes = deliveryAttributes(qos, isRetained),
    )

    fun received(
        topic: String,
        payload: ByteArray,
        qos: MqttQos = MqttQos.AT_MOST_ONCE,
        isRetained: Boolean = false,
    ) = record(
        kind = StreamEventKind.PUBLISH,
        direction = StreamDirection.RECEIVED,
        topic = topic,
        payload = payload,
        attributes = deliveryAttributes(qos, isRetained),
    )

    fun disconnected(reason: String = "") {
        record(
            kind = StreamEventKind.DISCONNECT,
            direction = StreamDirection.LOCAL,
            payload = reason.encodeToByteArray(),
        )
        stream?.close()
    }

    fun failed(error: Throwable) {
        stream?.fail(error)
    }

    private fun deliveryAttributes(
        qos: MqttQos,
        isRetained: Boolean,
    ): Map<StreamAttribute, String> = mapOf(
        StreamAttribute.QOS to qos.ordinal.toString(),
        StreamAttribute.RETAINED to isRetained.toString(),
    )

    private fun record(
        kind: StreamEventKind,
        direction: StreamDirection,
        topic: String = "",
        payload: ByteArray = ByteArray(0),
        attributes: Map<StreamAttribute, String> = emptyMap(),
    ) {
        stream?.record(
            StreamEvent(
                kind = kind,
                direction = direction,
                name = topic,
                payload = payload.copyOf(),
                isBinary = true,
                attributes = attributes,
            ),
        )
    }
}
