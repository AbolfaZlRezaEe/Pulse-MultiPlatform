package org.abolestan.pulsios.stream

import org.abolestan.pulsios.InternalPulsiosApi
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.model.stream.StreamProtocol

/** Used by the integrations to record a WebSocket connection. */
@InternalPulsiosApi
class WebSocketCapture(
    private val recorder: NetworkRecorder,
    private val id: String,
    url: String,
) {
    private companion object {
        const val BYTE_MASK = 0xff
        const val BYTE_BITS = 8
        const val CLOSE_CODE_SIZE = 2
    }

    private val socketIoDecoder = if (SocketIoDecoder.isSocketIo(url)) SocketIoDecoder() else null

    var isClosed = false
        private set

    fun open(response: ResponseRecord?) {
        recorder.openStream(
            id = id,
            protocol = if (socketIoDecoder == null) StreamProtocol.WEB_SOCKET else StreamProtocol.SOCKET_IO,
            response = response,
        )
        recorder.streamEvents(id) { listOf(StreamEvent(StreamEventKind.OPEN, StreamDirection.LOCAL)) }
    }

    fun record(messages: () -> List<WebSocketMessage>) = recorder.streamEvents(id) { messages().map(::event) }

    fun fail(description: String) = recorder.streamEvents(id) {
        listOf(
            StreamEvent(
                kind = StreamEventKind.ERROR,
                direction = StreamDirection.LOCAL,
                payload = description.encodeToByteArray(),
            ),
        )
    }

    private fun event(message: WebSocketMessage): StreamEvent = when (message.type) {
        WebSocketFrameType.TEXT, WebSocketFrameType.BINARY -> socketIoDecoder?.decode(message) ?: StreamEvent(
            kind = StreamEventKind.MESSAGE,
            direction = message.direction,
            payload = message.payload,
            size = message.size,
            isTruncated = message.isTruncated,
            isBinary = message.type == WebSocketFrameType.BINARY,
        )
        WebSocketFrameType.PING -> control(message, StreamEventKind.PING)
        WebSocketFrameType.PONG -> control(message, StreamEventKind.PONG)
        WebSocketFrameType.CLOSE -> close(message)
    }

    private fun control(
        message: WebSocketMessage,
        kind: StreamEventKind,
    ): StreamEvent = StreamEvent(
        kind = kind,
        direction = message.direction,
        payload = message.payload,
    )

    private fun close(message: WebSocketMessage): StreamEvent {
        isClosed = true
        val payload = message.payload
        val attributes = if (payload.size < CLOSE_CODE_SIZE) {
            emptyMap()
        } else {
            val code = (payload[0].toInt() and BYTE_MASK shl BYTE_BITS) or (payload[1].toInt() and BYTE_MASK)
            val reason = payload.decodeToString(CLOSE_CODE_SIZE)
            buildMap {
                put(StreamAttribute.CLOSE_CODE, code.toString())
                if (reason.isNotEmpty()) put(StreamAttribute.REASON, reason)
            }
        }
        return StreamEvent(
            kind = StreamEventKind.CLOSE,
            direction = message.direction,
            size = payload.size.toLong(),
            attributes = attributes,
        )
    }
}
