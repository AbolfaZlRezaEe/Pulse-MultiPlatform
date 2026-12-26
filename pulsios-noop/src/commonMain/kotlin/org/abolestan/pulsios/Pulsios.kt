package org.abolestan.pulsios

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.recording.MqttRecording
import org.abolestan.pulsios.recording.SocketIoRecording
import org.abolestan.pulsios.redaction.RedactionRules

/**
 * The release build replacement of `Pulsios`. It records, stores and sends nothing, and never starts.
 * It has the same recording API as `pulsios`, but no `delegate`, and none of what `pulsios` marks as `InternalPulsiosApi`.
 */
object Pulsios {
    /** Always `false` here, `true` in `pulsios`. */
    const val IS_AVAILABLE: Boolean = false

    /** Always `false`. */
    val isStarted: Boolean = false

    /** Always `false`. */
    val isOpen: StateFlow<Boolean> = MutableStateFlow(false)

    /** Kept, but not used. */
    var ignoredCallSitePackages: Set<String> = emptySet()

    /** Kept, but not used. */
    var redactionRules: RedactionRules = RedactionRules()

    /** Does nothing. */
    fun start() = Unit

    /** Does nothing. */
    fun log(
        level: LogLevel,
        label: String,
        message: String,
        metadata: Map<String, String> = emptyMap(),
        throwable: Throwable? = null,
        callSite: Throwable? = null,
    ) = Unit

    /** Does nothing. */
    fun reportDecodingFailure(
        method: String,
        url: String,
        cause: Throwable,
    ) = Unit

    /** Returns a recording that does nothing. */
    fun recordSocketIo(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): SocketIoRecording = SocketIoRecording()

    /** Returns a recording that does nothing. */
    fun recordMqtt(url: String): MqttRecording = MqttRecording()
}
