package org.abolestan.pulsios.capture

import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.stream.EventStreamCapture
import org.abolestan.pulsios.stream.WebSocketCapture
import org.abolestan.pulsios.stream.WebSocketFrameType
import org.abolestan.pulsios.stream.WebSocketMessage
import platform.Foundation.NSData

/**
 * One event stream or WebSocket reported through [IosNetworkCapture]. The message functions are for WebSockets,
 * [receive] and [finish] for server sent events. Frame payloads over 256 KB are cut.
 */
class IosStreamCapture internal constructor(
    private val events: EventStreamCapture?,
    private val socket: WebSocketCapture?,
    private val payloadLimit: Long,
) {
    private companion object {
        const val CLOSE_CODE_BITS = 8
    }

    /**
     * Records that the WebSocket opened.
     *
     * @param statusCode the handshake status, normally 101.
     * @param headers the handshake response headers.
     */
    fun open(
        statusCode: Int,
        headers: Map<String, String>,
    ) {
        socket?.open(ResponseRecord(statusCode, headers))
    }

    /** Records the next bytes of an event stream. They may split events anywhere. */
    fun receive(data: NSData) {
        events?.receive { data.toByteArray() }
    }

    /**
     * Records a text frame.
     *
     * @param text the message.
     * @param isSent `true` if your app sent it.
     */
    fun message(
        text: String,
        isSent: Boolean,
    ) = record {
        val payload = text.encodeToByteArray()
        message(
            type = WebSocketFrameType.TEXT,
            isSent = isSent,
            payload = limited(payload),
            size = payload.size.toLong(),
        )
    }

    /**
     * Records a binary frame.
     *
     * @param data the message.
     * @param isSent `true` if your app sent it.
     */
    fun message(
        data: NSData,
        isSent: Boolean,
    ) = record {
        val payload = data.toByteArray()
        message(
            type = WebSocketFrameType.BINARY,
            isSent = isSent,
            payload = limited(payload),
            size = payload.size.toLong(),
        )
    }

    /** Records a ping your app sent. */
    fun ping() = record { message(WebSocketFrameType.PING, true) }

    /** Records a pong that was received. */
    fun pong() = record { message(WebSocketFrameType.PONG, false) }

    /**
     * Records a close frame. Call `IosNetworkCapture.complete` afterwards.
     *
     * @param code the close code.
     * @param reason the close reason bytes.
     * @param isSent `true` if your app closed.
     */
    fun close(
        code: Int,
        reason: NSData?,
        isSent: Boolean,
    ) = record {
        message(
            type = WebSocketFrameType.CLOSE,
            isSent = isSent,
            payload = byteArrayOf((code shr CLOSE_CODE_BITS).toByte(), code.toByte()) +
                (reason?.toByteArray() ?: ByteArray(0)),
        )
    }

    /** Ends an event stream. Call `IosNetworkCapture.complete` afterwards. */
    fun finish() {
        events?.finish()
    }

    private fun record(create: () -> WebSocketMessage) {
        socket?.record { listOf(create()) }
    }

    private fun message(
        type: WebSocketFrameType,
        isSent: Boolean,
        payload: ByteArray = ByteArray(0),
        size: Long = payload.size.toLong(),
    ): WebSocketMessage = WebSocketMessage(
        type = type,
        direction = if (isSent) StreamDirection.SENT else StreamDirection.RECEIVED,
        payload = payload,
        size = size,
    )

    private fun limited(payload: ByteArray): ByteArray =
        if (payload.size > payloadLimit) payload.copyOf(payloadLimit.toInt()) else payload
}
