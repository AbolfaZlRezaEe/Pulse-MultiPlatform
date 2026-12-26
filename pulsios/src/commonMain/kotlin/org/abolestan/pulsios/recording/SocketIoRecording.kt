package org.abolestan.pulsios.recording

import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.stream.StreamEvent

/**
 * Reports the traffic of one Socket.IO connection by hand. Get one from `Pulsios.recordSocketIo`.
 *
 * Each call adds one event to the connection's entry. Payloads are redacted, and a payload over 256 KB is cut.
 * While the connection is open, its oldest events are dropped after 10,000 events or 8 MB.
 *
 * Do not use it for a connection that OkHttp or Ktor already records, or it appears twice.
 */
class SocketIoRecording internal constructor(
    private val stream: StreamRecording?,
) {
    private companion object {
        const val DEFAULT_NAMESPACE = "/"
    }

    /**
     * Records that the server accepted the connection.
     *
     * @param namespace the Socket.IO namespace.
     */
    fun connected(namespace: String = DEFAULT_NAMESPACE) = record(
        kind = StreamEventKind.CONNECT,
        direction = StreamDirection.RECEIVED,
        namespace = namespace,
    )

    /**
     * Records a connection error. It does not end the entry.
     *
     * @param message the error text from the server or client.
     * @param namespace the Socket.IO namespace.
     */
    fun connectionRefused(
        message: String,
        namespace: String = DEFAULT_NAMESPACE,
    ) = record(
        kind = StreamEventKind.CONNECT_ERROR,
        direction = StreamDirection.RECEIVED,
        payload = message,
        namespace = namespace,
    )

    /**
     * Records an event your app emitted.
     *
     * @param event the event name.
     * @param arguments the arguments as text, usually JSON.
     * @param namespace the Socket.IO namespace.
     * @param acknowledgementId the acknowledgement id, if one was requested.
     */
    fun sent(
        event: String,
        arguments: String = "",
        namespace: String = DEFAULT_NAMESPACE,
        acknowledgementId: Int? = null,
    ) = record(
        kind = StreamEventKind.EVENT,
        direction = StreamDirection.SENT,
        name = event,
        payload = arguments,
        namespace = namespace,
        acknowledgementId = acknowledgementId,
    )

    /**
     * Records an event received from the server.
     *
     * @param event the event name.
     * @param arguments the arguments as text, usually JSON.
     * @param namespace the Socket.IO namespace.
     * @param acknowledgementId the acknowledgement id, if one was requested.
     */
    fun received(
        event: String,
        arguments: String = "",
        namespace: String = DEFAULT_NAMESPACE,
        acknowledgementId: Int? = null,
    ) = record(
        kind = StreamEventKind.EVENT,
        direction = StreamDirection.RECEIVED,
        name = event,
        payload = arguments,
        namespace = namespace,
        acknowledgementId = acknowledgementId,
    )

    /**
     * Records an acknowledgement your app sent.
     *
     * @param event the name of the acknowledged event.
     * @param arguments the reply arguments as text.
     * @param namespace the Socket.IO namespace.
     * @param acknowledgementId the acknowledgement id.
     */
    fun acknowledgementSent(
        event: String,
        arguments: String = "",
        namespace: String = DEFAULT_NAMESPACE,
        acknowledgementId: Int? = null,
    ) = record(
        kind = StreamEventKind.ACKNOWLEDGEMENT,
        direction = StreamDirection.SENT,
        name = event,
        payload = arguments,
        namespace = namespace,
        acknowledgementId = acknowledgementId,
    )

    /**
     * Records an acknowledgement received from the server.
     *
     * @param event the name of the acknowledged event.
     * @param arguments the reply arguments as text.
     * @param namespace the Socket.IO namespace.
     * @param acknowledgementId the acknowledgement id.
     */
    fun acknowledgementReceived(
        event: String,
        arguments: String = "",
        namespace: String = DEFAULT_NAMESPACE,
        acknowledgementId: Int? = null,
    ) = record(
        kind = StreamEventKind.ACKNOWLEDGEMENT,
        direction = StreamDirection.RECEIVED,
        name = event,
        payload = arguments,
        namespace = namespace,
        acknowledgementId = acknowledgementId,
    )

    /**
     * Records a disconnect. It does not end the entry, so the client can connect again; call [closed] when it is over.
     *
     * @param reason why it disconnected.
     * @param namespace the Socket.IO namespace.
     */
    fun disconnected(
        reason: String = "",
        namespace: String = DEFAULT_NAMESPACE,
    ) = record(
        kind = StreamEventKind.DISCONNECT,
        direction = StreamDirection.LOCAL,
        payload = reason,
        namespace = namespace,
    )

    /** Ends the entry as successful. */
    fun closed() {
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

    private fun record(
        kind: StreamEventKind,
        direction: StreamDirection,
        namespace: String,
        name: String = "",
        payload: String = "",
        acknowledgementId: Int? = null,
    ) {
        stream?.record(
            StreamEvent(
                kind = kind,
                direction = direction,
                name = name,
                payload = payload.encodeToByteArray(),
                attributes = buildMap {
                    put(StreamAttribute.NAMESPACE, namespace)
                    if (acknowledgementId != null) put(StreamAttribute.ACKNOWLEDGEMENT_ID, acknowledgementId.toString())
                },
            ),
        )
    }
}
