package org.abolestan.pulsios.format

import kotlinx.serialization.json.Json
import org.abolestan.pulsios.model.DecodingErrorRecord

private const val HEX_ROW = 16
private const val HEX_LIMIT = 65_536
private const val MARKUP_LIMIT = 1_000_000
private val markupPattern = Regex("""<!--[\s\S]*?-->|</?[A-Za-z!][^>]*>""")
private val attributePattern = Regex("""\s([A-Za-z_:][\w:.-]*)(=)("[^"]*"|'[^']*')?""")
private val tagNamePattern = Regex("""^</?[A-Za-z!][\w:.-]*""")

internal fun bodyKind(
    data: ByteArray,
    contentType: String?,
): BodyKind {
    val type = contentType.orEmpty().lowercase()
    return when {
        type.startsWith("image/") && !type.contains("svg") -> BodyKind.IMAGE
        type.contains("pdf") -> BodyKind.PDF
        !isTextual(data) -> BodyKind.BINARY
        type.contains("html") -> BodyKind.HTML
        else -> BodyKind.TEXT
    }
}

internal fun isTextual(data: ByteArray): Boolean = textOrNull(data) != null

internal fun textOrNull(data: ByteArray): String? {
    if (data.any { it == 0.toByte() }) return null
    return runCatching { data.decodeToString(throwOnInvalidSequence = true) }.getOrNull()
}

internal fun formatBody(
    data: ByteArray,
    contentType: String?,
    decodingError: DecodingErrorRecord? = null,
): StyledContent {
    val type = contentType.orEmpty().lowercase()
    val text = textOrNull(data)
        ?: return StyledContent("${formatBytes(data.size.toLong())} (${contentType ?: "–"})")
    if (type.contains("x-www-form-urlencoded")) return formBody(text)
    if (type.contains("html") || type.contains("xml") || type.contains("svg")) return markup(text)
    val trimmed = text.trimStart()
    if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
        runCatching { Json.parseToJsonElement(text) }.getOrNull()?.let { return JsonPrinter(decodingError).print(it) }
    }
    return StyledContent(text)
}

private fun formBody(text: String): StyledContent {
    val builder = StringBuilder()
    val spans = SpanList()
    UrlParts("?$text").queryItems.forEach { (name, value) ->
        val start = builder.length
        builder.append(name)
        spans.add(start, builder.length, TokenKind.KEY)
        builder.append(": ").append(value).append('\n')
    }
    return StyledContent(builder.toString().trimEnd('\n'), spans)
}

private fun markup(text: String): StyledContent {
    val spans = SpanList()
    markupPattern.findAll(text.take(MARKUP_LIMIT)).forEach { match ->
        val start = match.range.first
        if (match.value.startsWith("<!--")) {
            spans.add(start, match.range.last + 1, TokenKind.SECONDARY)
            return@forEach
        }
        val name = tagNamePattern.find(match.value)?.value ?: return@forEach
        spans.add(start, start + name.length, TokenKind.TAG)
        attributePattern.findAll(match.value).forEach { attribute ->
            val nameStart = start + attribute.range.first + 1
            spans.add(nameStart, nameStart + attribute.groupValues[1].length, TokenKind.ATTRIBUTE)
            val value = attribute.groupValues[3]
            if (value.isNotEmpty()) {
                val valueEnd = start + attribute.range.last + 1
                spans.add(valueEnd - value.length, valueEnd, TokenKind.STRING)
            }
        }
        spans.add(match.range.last, match.range.last + 1, TokenKind.TAG)
    }
    return StyledContent(text, spans)
}

internal fun hexDump(data: ByteArray): StyledContent {
    val builder = StringBuilder()
    val spans = SpanList()
    var offset = 0
    val size = minOf(data.size, HEX_LIMIT)
    while (offset < size) {
        val end = minOf(offset + HEX_ROW, size)
        val start = builder.length
        builder.append(offset.toString(HEX_ROW).padStart(8, '0'))
        spans.add(start, builder.length, TokenKind.SECONDARY)
        builder.append("  ")
        for (index in offset until offset + HEX_ROW) {
            if (index < end) {
                builder.append((data[index].toInt() and 0xff).toString(HEX_ROW).padStart(2, '0')).append(' ')
            } else {
                builder.append("   ")
            }
        }
        builder.append(' ')
        for (index in offset until end) {
            val code = data[index].toInt() and 0xff
            builder.append(if (code in 32..126) code.toChar() else '.')
        }
        builder.append('\n')
        offset = end
    }
    return StyledContent(builder.toString().trimEnd('\n'), spans)
}
