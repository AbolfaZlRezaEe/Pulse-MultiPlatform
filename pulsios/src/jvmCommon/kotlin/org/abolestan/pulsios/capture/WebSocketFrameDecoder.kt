package org.abolestan.pulsios.capture

import okio.Buffer
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.stream.WebSocketFrameType
import org.abolestan.pulsios.stream.WebSocketMessage

internal class WebSocketFrameDecoder(
    private val direction: StreamDirection,
    private val payloadLimit: Long,
    private val inflater: WebSocketInflater?,
) {
    private companion object {
        const val HEADER_SIZE = 2L
        const val MASK_SIZE = 4L
        const val FLAG_FINAL = 0x80
        const val FLAG_COMPRESSED = 0x40
        const val FLAG_MASKED = 0x80
        const val OPCODE_MASK = 0x0f
        const val LENGTH_MASK = 0x7f
        const val CONTROL_OPCODE = 0x08
        const val SHORT_LENGTH = 126
        const val LONG_LENGTH = 127
        const val UNSIGNED_SHORT = 0xffff
        const val CHUNK_SIZE = 8_192L
    }

    private val input = Buffer()
    private val message = Buffer()
    private val control = Buffer()
    private val mask = ByteArray(MASK_SIZE.toInt())
    private var isInPayload = false
    private var isFinal = false
    private var isMasked = false
    private var isMessageCompressed = false
    private var opcode = 0
    private var messageOpcode = 0
    private var remaining = 0L
    private var position = 0L
    private var messageSize = 0L

    fun feed(bytes: ByteArray): List<WebSocketMessage> {
        input.write(bytes)
        val messages = mutableListOf<WebSocketMessage>()
        while (if (isInPayload) readPayload(messages) else readHeader()) Unit
        return messages
    }

    private fun readHeader(): Boolean {
        if (input.size < HEADER_SIZE) return false
        val second = input[1].toInt()
        val shortLength = second and LENGTH_MASK
        val hasMask = second and FLAG_MASKED != 0
        val lengthSize = when (shortLength) {
            SHORT_LENGTH -> Short.SIZE_BYTES
            LONG_LENGTH -> Long.SIZE_BYTES
            else -> 0
        }
        if (input.size < HEADER_SIZE + lengthSize + if (hasMask) MASK_SIZE else 0) return false
        val first = input.readByte().toInt()
        input.skip(1)
        remaining = when (shortLength) {
            SHORT_LENGTH -> (input.readShort().toInt() and UNSIGNED_SHORT).toLong()
            LONG_LENGTH -> input.readLong()
            else -> shortLength.toLong()
        }
        isMasked = hasMask
        if (hasMask) input.readFully(mask)
        isFinal = first and FLAG_FINAL != 0
        opcode = first and OPCODE_MASK
        position = 0
        isInPayload = true
        if (opcode and CONTROL_OPCODE == 0 && opcode != 0) {
            messageOpcode = opcode
            isMessageCompressed = first and FLAG_COMPRESSED != 0
            messageSize = 0
        }
        return true
    }

    private fun readPayload(messages: MutableList<WebSocketMessage>): Boolean {
        val isControl = opcode and CONTROL_OPCODE != 0
        while (remaining > 0) {
            if (input.exhausted()) return false
            val chunk = input.readByteArray(minOf(remaining, input.size, CHUNK_SIZE))
            if (isMasked) unmask(chunk)
            position += chunk.size
            remaining -= chunk.size
            if (isControl) control.write(chunk) else append(chunk)
        }
        isInPayload = false
        when {
            isControl -> complete(opcode, control.size, control)?.let(messages::add)
            isFinal -> {
                if (isMessageCompressed) inflater?.finish(::keep)
                complete(messageOpcode, messageSize, message)?.let(messages::add)
            }
        }
        return true
    }

    private fun complete(
        opcode: Int,
        size: Long,
        payload: Buffer,
    ): WebSocketMessage? {
        val content = payload.readByteArray()
        val type = WebSocketFrameType.entries.firstOrNull { it.opcode == opcode } ?: return null
        return WebSocketMessage(
            type = type,
            direction = direction,
            payload = content,
            size = size,
        )
    }

    private fun append(chunk: ByteArray) {
        if (isMessageCompressed && inflater != null) inflater.inflate(chunk, ::keep) else keep(chunk, chunk.size)
    }

    private fun keep(
        bytes: ByteArray,
        count: Int,
    ) {
        messageSize += count
        message.write(bytes, 0, minOf(count.toLong(), payloadLimit - message.size).coerceAtLeast(0).toInt())
    }

    private fun unmask(chunk: ByteArray) {
        chunk.indices.forEach { index ->
            val key = mask[((position + index) % MASK_SIZE).toInt()].toInt()
            chunk[index] = (chunk[index].toInt() xor key).toByte()
        }
    }
}
