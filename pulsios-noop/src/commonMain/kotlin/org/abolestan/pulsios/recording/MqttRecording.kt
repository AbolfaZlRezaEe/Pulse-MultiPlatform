package org.abolestan.pulsios.recording

/** A `MqttRecording` that does nothing. None of its functions records anything. */
class MqttRecording internal constructor() {
    fun connecting(
        clientId: String,
        isCleanSession: Boolean = true,
        keepAliveSeconds: Int = 0,
    ) = Unit

    fun connected(
        returnCode: Int = 0,
        isSessionPresent: Boolean = false,
    ) = Unit

    fun subscribed(
        topic: String,
        qos: MqttQos = MqttQos.AT_MOST_ONCE,
    ) = Unit

    fun unsubscribed(topic: String) = Unit

    fun published(
        topic: String,
        payload: ByteArray,
        qos: MqttQos = MqttQos.AT_MOST_ONCE,
        isRetained: Boolean = false,
    ) = Unit

    fun received(
        topic: String,
        payload: ByteArray,
        qos: MqttQos = MqttQos.AT_MOST_ONCE,
        isRetained: Boolean = false,
    ) = Unit

    fun disconnected(reason: String = "") = Unit

    fun failed(error: Throwable) = Unit
}
