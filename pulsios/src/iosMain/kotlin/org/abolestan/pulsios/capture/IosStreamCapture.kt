package org.abolestan.pulsios.capture

import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.stream.EventStreamCapture
import org.abolestan.pulsios.stream.WebSocketCapture
import org.abolestan.pulsios.stream.WebSocketFrameType
import org.abolestan.pulsios.stream.WebSocketMessage
import platform.Foundation.NSData

class IosStreamCapture(
    private val events: EventStreamCapture?,
    private val socket: WebSocketCapture?,
    private val payloadLimit: Long,
) {
    private companion object {
        const val CLOSE_CODE_BITS = 8
    }

    fun open(
        statusCode: Int,
        headers: Map<String, String>,
    ) {
        socket?.open(ResponseRecord(statusCode, headers))
    }

    fun receive(data: NSData) {
        events?.receive { data.toByteArray() }
    }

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

    fun ping() = record { message(WebSocketFrameType.PING, true) }

    fun pong() = record { message(WebSocketFrameType.PONG, false) }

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
