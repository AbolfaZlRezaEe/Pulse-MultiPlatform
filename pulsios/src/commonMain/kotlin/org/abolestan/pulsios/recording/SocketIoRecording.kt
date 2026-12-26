package org.abolestan.pulsios.recording

import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.stream.StreamEvent

class SocketIoRecording internal constructor(
    private val stream: StreamRecording?,
) {
    private companion object {
        const val DEFAULT_NAMESPACE = "/"
    }

    fun connected(namespace: String = DEFAULT_NAMESPACE) = record(
        kind = StreamEventKind.CONNECT,
        direction = StreamDirection.RECEIVED,
        namespace = namespace,
    )

    fun connectionRefused(
        message: String,
        namespace: String = DEFAULT_NAMESPACE,
    ) = record(
        kind = StreamEventKind.CONNECT_ERROR,
        direction = StreamDirection.RECEIVED,
        payload = message,
        namespace = namespace,
    )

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

    fun disconnected(
        reason: String = "",
        namespace: String = DEFAULT_NAMESPACE,
    ) = record(
        kind = StreamEventKind.DISCONNECT,
        direction = StreamDirection.LOCAL,
        payload = reason,
        namespace = namespace,
    )

    fun closed() {
        stream?.close()
    }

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
