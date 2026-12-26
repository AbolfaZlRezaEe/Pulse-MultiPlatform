package org.abolestan.pulsios.recording

/** MQTT quality of service level: 0, 1 and 2. */
enum class MqttQos {
    AT_MOST_ONCE,
    AT_LEAST_ONCE,
    EXACTLY_ONCE,
}
