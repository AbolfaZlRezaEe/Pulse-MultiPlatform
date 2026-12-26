package org.abolestan.pulsios.stream

import okio.Buffer
import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind

internal class ServerSentEventDecoder(
    private val payloadLimit: Long,
) {
    private companion object {
        const val DEFAULT_NAME = "message"
        const val BYTE_ORDER_MARK = '\uFEFF'
        const val NULL_CHARACTER = '\u0000'
        const val LINE_FEED = '\n'.code.toByte()
        const val CARRIAGE_RETURN = '\r'.code.toByte()
    }

    private val line = Buffer()
    private val data = Buffer()
    private var lineSize = 0L
    private var dataSize = 0L
    private var hasData = false
    private var isFirstLine = true
    private var isAfterCarriageReturn = false
    private var name = ""
    private var retry = ""
    private var lastId = ""

    fun feed(bytes: ByteArray): List<StreamEvent> {
        val events = mutableListOf<StreamEvent>()
        var start = 0
        bytes.forEachIndexed { index, byte ->
            if (byte != LINE_FEED && byte != CARRIAGE_RETURN) {
                isAfterCarriageReturn = false
                return@forEachIndexed
            }
            if (byte == LINE_FEED && isAfterCarriageReturn) {
                isAfterCarriageReturn = false
            } else {
                append(bytes, start, index)
                completeLine()?.let(events::add)
                isAfterCarriageReturn = byte == CARRIAGE_RETURN
            }
            start = index + 1
        }
        append(bytes, start, bytes.size)
        return events
    }

    fun finish(): List<StreamEvent> = listOfNotNull(
        if (lineSize > 0) completeLine() else null,
        dispatch(),
    )

    private fun append(
        bytes: ByteArray,
        start: Int,
        end: Int,
    ) {
        val kept = minOf((end - start).toLong(), payloadLimit - line.size).coerceAtLeast(0).toInt()
        line.write(bytes, start, kept)
        lineSize += end - start
    }

    private fun completeLine(): StreamEvent? {
        val missing = lineSize - line.size
        val text = line.readUtf8().let { if (isFirstLine) it.trimStart(BYTE_ORDER_MARK) else it }
        lineSize = 0
        isFirstLine = false
        if (text.isEmpty()) return dispatch()
        val field = text.substringBefore(':')
        val value = text.substringAfter(':', "").removePrefix(" ")
        when (field) {
            "" -> return StreamEvent(
                kind = StreamEventKind.COMMENT,
                direction = StreamDirection.RECEIVED,
                payload = value.encodeToByteArray(),
            )
            "event" -> name = value
            "data" -> appendData(value, missing)
            "id" -> if (NULL_CHARACTER !in value) lastId = value
            "retry" -> retry = value
        }
        return null
    }

    private fun appendData(
        value: String,
        missing: Long,
    ) {
        val bytes = (if (hasData) "\n$value" else value).encodeToByteArray()
        hasData = true
        dataSize += bytes.size + missing
        data.write(bytes, 0, minOf(bytes.size.toLong(), payloadLimit - data.size).coerceAtLeast(0).toInt())
    }

    private fun dispatch(): StreamEvent? {
        val event = if (hasData || name.isNotEmpty()) {
            StreamEvent(
                kind = StreamEventKind.MESSAGE,
                direction = StreamDirection.RECEIVED,
                name = name.ifEmpty { DEFAULT_NAME },
                isTruncated = dataSize > data.size,
                payload = data.readByteArray(),
                size = dataSize,
                attributes = buildMap {
                    if (lastId.isNotEmpty()) put(StreamAttribute.ID, lastId)
                    if (retry.isNotEmpty()) put(StreamAttribute.RETRY, retry)
                },
            )
        } else {
            null
        }
        if (event != null) retry = ""
        name = ""
        hasData = false
        dataSize = 0
        return event
    }
}
