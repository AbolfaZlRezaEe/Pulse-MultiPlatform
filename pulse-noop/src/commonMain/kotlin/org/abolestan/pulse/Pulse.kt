package org.abolestan.pulse

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.abolestan.pulse.model.LogLevel
import org.abolestan.pulse.recording.MqttRecording
import org.abolestan.pulse.recording.SocketIoRecording
import org.abolestan.pulse.redaction.RedactionRules

object Pulse {
    const val IS_AVAILABLE: Boolean = false

    val isStarted: Boolean = false

    val isOpen: StateFlow<Boolean> = MutableStateFlow(false)

    var ignoredCallSitePackages: Set<String> = emptySet()

    var redactionRules: RedactionRules = RedactionRules()

    fun start() = Unit

    fun log(
        level: LogLevel,
        label: String,
        message: String,
        metadata: Map<String, String> = emptyMap(),
        throwable: Throwable? = null,
        callSite: Throwable? = null,
    ) = Unit

    fun reportDecodingFailure(
        method: String,
        url: String,
        cause: Throwable,
    ) = Unit

    fun recordSocketIo(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): SocketIoRecording = SocketIoRecording()

    fun recordMqtt(url: String): MqttRecording = MqttRecording()
}
