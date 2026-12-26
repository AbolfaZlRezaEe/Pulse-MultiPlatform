package org.abolestan.pulsios.export

import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.format.TokenKind

private val style = """
body { font: 13px ui-monospace, Menlo, monospace; white-space: pre-wrap; word-break: break-all; padding: 16px; }
.heading { font: 600 15px -apple-system, sans-serif; color: #86868b; }
.secondary { color: #86868b; }
.key { font-weight: 600; }
.punctuation { color: #71808d; }
.string, .tag { color: #ff3b30; }
.number, .attribute { color: #1c00cf; }
.keyword { color: #ff2d55; }
hr { border: none; border-top: 1px solid #8884; margin: 24px 0; }
@media (prefers-color-scheme: dark) { body { background: #1c1c1e; color: #fff; } .number, .attribute { color: #d0bf69; } }
""".trimIndent()

internal fun htmlDocument(contents: List<StyledContent>): String = buildString {
    append("<!DOCTYPE html>\n<html dir=\"auto\"><head><meta charset=\"utf-8\">")
    append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"><style>")
    append(style)
    append("</style></head><body>")
    contents.forEachIndexed { index, content ->
        if (index > 0) append("<hr>")
        append(htmlFragment(content))
    }
    append("</body></html>")
}

private fun htmlFragment(content: StyledContent): String = buildString {
    var position = 0
    content.spans.sortedBy { it.start }.forEach { span ->
        if (span.start < position) return@forEach
        append(escapedHtml(content.text.substring(position, span.start)))
        val text = escapedHtml(content.text.substring(span.start, span.end))
        if (span.kind == TokenKind.PLAIN) {
            append(text)
        } else {
            append("<span class=\"").append(span.kind.name.lowercase()).append("\">").append(text).append("</span>")
        }
        position = span.end
    }
    append(escapedHtml(content.text.substring(position)))
}

private fun escapedHtml(value: String): String =
    value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
