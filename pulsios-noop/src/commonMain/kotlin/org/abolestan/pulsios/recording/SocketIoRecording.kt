package org.abolestan.pulsios.recording

/** A `SocketIoRecording` that does nothing. None of its functions records anything. */
class SocketIoRecording internal constructor() {
    private companion object {
        const val DEFAULT_NAMESPACE = "/"
    }

    fun connected(namespace: String = DEFAULT_NAMESPACE) = Unit

    fun connectionRefused(
        message: String,
        namespace: String = DEFAULT_NAMESPACE,
    ) = Unit

    fun sent(
        event: String,
        arguments: String = "",
        namespace: String = DEFAULT_NAMESPACE,
        acknowledgementId: Int? = null,
    ) = Unit

    fun received(
        event: String,
        arguments: String = "",
        namespace: String = DEFAULT_NAMESPACE,
        acknowledgementId: Int? = null,
    ) = Unit

    fun acknowledgementSent(
        event: String,
        arguments: String = "",
        namespace: String = DEFAULT_NAMESPACE,
        acknowledgementId: Int? = null,
    ) = Unit

    fun acknowledgementReceived(
        event: String,
        arguments: String = "",
        namespace: String = DEFAULT_NAMESPACE,
        acknowledgementId: Int? = null,
    ) = Unit

    fun disconnected(
        reason: String = "",
        namespace: String = DEFAULT_NAMESPACE,
    ) = Unit

    fun closed() = Unit

    fun failed(error: Throwable) = Unit
}
