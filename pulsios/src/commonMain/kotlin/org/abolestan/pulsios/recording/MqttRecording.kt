package org.abolestan.pulsios.recording

import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.stream.StreamEvent

/**
 * Reports the traffic of one MQTT connection by hand. Get one from `Pulsios.recordMqtt`.
 *
 * Each call adds one event to the connection's entry. Payloads are copied and redacted, and a payload over 256 KB is cut.
 * While the connection is open, its oldest events are dropped after 10,000 events or 8 MB.
 */
class MqttRecording internal constructor(
    private val stream: StreamRecording?,
) {
    /**
     * Records the CONNECT packet.
     *
     * @param clientId the MQTT client identifier.
     * @param isCleanSession the clean session flag.
     * @param keepAliveSeconds the keep alive interval in seconds.
     */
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

    /**
     * Records the CONNACK packet. A non zero return code does not end the entry; call [failed] for that.
     *
     * @param returnCode the return code of the broker, 0 means accepted.
     * @param isSessionPresent the session present flag.
     */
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

    /**
     * Records a subscription.
     *
     * @param topic the topic filter.
     * @param qos the requested quality of service.
     */
    fun subscribed(
        topic: String,
        qos: MqttQos = MqttQos.AT_MOST_ONCE,
    ) = record(
        kind = StreamEventKind.SUBSCRIBE,
        direction = StreamDirection.SENT,
        topic = topic,
        attributes = mapOf(StreamAttribute.QOS to qos.ordinal.toString()),
    )

    /**
     * Records an unsubscription.
     *
     * @param topic the topic filter.
     */
    fun unsubscribed(topic: String) = record(
        kind = StreamEventKind.UNSUBSCRIBE,
        direction = StreamDirection.SENT,
        topic = topic,
    )

    /**
     * Records a message your app published.
     *
     * @param topic the topic.
     * @param payload the message bytes.
     * @param qos the quality of service.
     * @param isRetained the retain flag.
     */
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

    /**
     * Records a message received from the broker.
     *
     * @param topic the topic.
     * @param payload the message bytes.
     * @param qos the quality of service.
     * @param isRetained the retain flag.
     */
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

    /**
     * Records a disconnect and ends the entry as successful.
     *
     * @param reason why it disconnected.
     */
    fun disconnected(reason: String = "") {
        record(
            kind = StreamEventKind.DISCONNECT,
            direction = StreamDirection.LOCAL,
            payload = reason.encodeToByteArray(),
        )
        stream?.close()
    }

    /**
     * Records [error] as an event and ends the entry as failed.
     *
     * @param error what broke the connection.
     */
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
