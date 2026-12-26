package org.abolestan.pulsios.stream

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind

internal class SocketIoDecoder {
    companion object {
        const val DEFAULT_NAMESPACE = "/"
        private const val PATH = "/socket.io"
        private const val VERSION_ITEM = "EIO"
        private const val PENDING_LIMIT = 1_000
        private const val BINARY_MESSAGE_PREFIX: Byte = 4
        private const val EVENT = '2'
        private const val BINARY_EVENT = '5'
        private const val BINARY_ACKNOWLEDGEMENT = '6'
        private val eventNamePattern = Regex("""^\s*\[\s*"((?:[^"\\]|\\.)*)"\s*,?""")

        fun isSocketIo(url: String): Boolean {
            val parts = UrlParts(url)
            return PATH in parts.path || parts.queryItems.any { it.first == VERSION_ITEM }
        }
    }

    private class Attachments(
        val name: String,
        var remaining: Int,
    )

    private val eventNames = LinkedHashMap<String, String>()
    private val attachments = mutableMapOf<StreamDirection, Attachments>()

    fun decode(message: WebSocketMessage): StreamEvent {
        if (message.type == WebSocketFrameType.BINARY) return attachment(message)
        val text = message.payload.decodeToString()
        return when (text.firstOrNull()) {
            '0' -> transport(message, StreamEventKind.OPEN, text)
            '1' -> transport(message, StreamEventKind.CLOSE, text)
            '2' -> transport(message, StreamEventKind.PING, text)
            '3' -> transport(message, StreamEventKind.PONG, text)
            '4' -> packet(message, text) ?: raw(message)
            '5' -> transport(message, StreamEventKind.UPGRADE, text)
            else -> raw(message)
        }
    }

    private fun transport(
        message: WebSocketMessage,
        kind: StreamEventKind,
        text: String,
    ): StreamEvent = StreamEvent(
        kind = kind,
        direction = message.direction,
        payload = text.substring(1).encodeToByteArray(),
        size = message.size,
        isTruncated = message.isTruncated,
    )

    private fun raw(message: WebSocketMessage): StreamEvent = StreamEvent(
        kind = StreamEventKind.MESSAGE,
        direction = message.direction,
        payload = message.payload,
        size = message.size,
        isTruncated = message.isTruncated,
        isBinary = message.type == WebSocketFrameType.BINARY,
    )

    private fun attachment(message: WebSocketMessage): StreamEvent {
        val pending = attachments[message.direction] ?: return raw(message)
        if (--pending.remaining <= 0) attachments -= message.direction
        val isPrefixed = message.payload.firstOrNull() == BINARY_MESSAGE_PREFIX
        return StreamEvent(
            kind = StreamEventKind.ATTACHMENT,
            direction = message.direction,
            name = pending.name,
            payload = if (isPrefixed) message.payload.copyOfRange(1, message.payload.size) else message.payload,
            size = message.size,
            isTruncated = message.isTruncated,
            isBinary = true,
        )
    }

    private fun packet(
        message: WebSocketMessage,
        text: String,
    ): StreamEvent? {
        val type = text.getOrNull(1) ?: return null
        val kind = when (type) {
            '0' -> StreamEventKind.CONNECT
            '1' -> StreamEventKind.DISCONNECT
            EVENT, BINARY_EVENT -> StreamEventKind.EVENT
            '3', BINARY_ACKNOWLEDGEMENT -> StreamEventKind.ACKNOWLEDGEMENT
            '4' -> StreamEventKind.CONNECT_ERROR
            else -> return null
        }
        var position = 2
        var attachmentCount = 0
        if (type == BINARY_EVENT || type == BINARY_ACKNOWLEDGEMENT) {
            val end = text.indexOf('-', position)
            attachmentCount = text.substring(position, maxOf(end, position)).toIntOrNull() ?: return null
            position = end + 1
        }
        var namespace = DEFAULT_NAMESPACE
        if (text.getOrNull(position) == '/') {
            val end = text.indexOf(',', position).takeIf { it >= 0 } ?: text.length
            namespace = text.substring(position, end)
            position = minOf(end + 1, text.length)
        }
        val idStart = position
        while (position < text.length && text[position].isDigit()) position++
        val acknowledgementId = text.substring(idStart, position)
        val body = text.substring(position)
        val isEvent = kind == StreamEventKind.EVENT
        val eventName = if (isEvent) eventNamePattern.find(body) ?: return null else null
        val name = when {
            eventName != null -> unescaped(eventName.groupValues[1])
            kind == StreamEventKind.ACKNOWLEDGEMENT ->
                eventNames.remove(key(message.direction, namespace, acknowledgementId)).orEmpty()
            else -> ""
        }
        if (isEvent && acknowledgementId.isNotEmpty()) {
            if (eventNames.size >= PENDING_LIMIT) eventNames -= eventNames.keys.first()
            eventNames[key(opposite(message.direction), namespace, acknowledgementId)] = name
        }
        if (attachmentCount > 0) attachments[message.direction] = Attachments(name, attachmentCount)
        return StreamEvent(
            kind = kind,
            direction = message.direction,
            name = name,
            payload = arguments(if (eventName == null) body else "[" + body.substring(eventName.range.last + 1)).encodeToByteArray(),
            size = message.size,
            isTruncated = message.isTruncated,
            attributes = buildMap {
                put(StreamAttribute.NAMESPACE, namespace)
                if (acknowledgementId.isNotEmpty()) put(StreamAttribute.ACKNOWLEDGEMENT_ID, acknowledgementId)
                if (attachmentCount > 0) put(StreamAttribute.ATTACHMENTS, attachmentCount.toString())
            },
        )
    }

    private fun arguments(body: String): String {
        val values = runCatching { Json.parseToJsonElement(body) as? JsonArray }.getOrNull() ?: return body
        return when (values.size) {
            0 -> ""
            1 -> values.single().toString()
            else -> values.toString()
        }
    }

    private fun unescaped(name: String): String = if ('\\' in name) {
        runCatching { (Json.parseToJsonElement("\"$name\"") as JsonPrimitive).content }.getOrDefault(name)
    } else {
        name
    }

    private fun opposite(direction: StreamDirection): StreamDirection =
        if (direction == StreamDirection.SENT) StreamDirection.RECEIVED else StreamDirection.SENT

    private fun key(
        direction: StreamDirection,
        namespace: String,
        id: String,
    ): String = "$direction $namespace $id"
}
