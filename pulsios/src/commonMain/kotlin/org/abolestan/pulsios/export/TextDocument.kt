package org.abolestan.pulsios.export

import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.format.SpanList
import org.abolestan.pulsios.format.TokenKind

internal class TextDocument {
    private val output = StringBuilder()
    private val spans = SpanList()

    fun heading(text: String) {
        if (output.isNotEmpty()) output.append('\n')
        append(text, TokenKind.HEADING)
        output.append('\n')
    }

    fun secondary(text: String) {
        append(text, TokenKind.SECONDARY)
        output.append('\n')
    }

    fun line(text: String) {
        output.append(text).append('\n')
    }

    fun entry(
        key: String,
        value: String,
    ) {
        append(key, TokenKind.KEY)
        output.append(": ").append(value).append('\n')
    }

    fun content(content: StyledContent) {
        val offset = output.length
        output.append(content.text).append('\n')
        spans.addAll(content.spans, offset)
    }

    fun build(): StyledContent {
        val text = output.toString().trimEnd('\n')
        spans.removeAfter(text.length)
        return StyledContent(text, spans)
    }

    private fun append(
        text: String,
        kind: TokenKind,
    ) {
        val start = output.length
        output.append(text)
        spans.add(start, output.length, kind)
    }
}
