package org.abolestan.pulsios.redaction

internal class SensitiveFieldScanner(
    private val names: SensitiveNames,
    private val replacement: String,
) {
    private companion object {
        const val ESCAPED_LENGTH = 6
        const val LITERAL_CHARACTERS = "+-._"
    }

    private val maxKeyLength = names.maxLength * ESCAPED_LENGTH

    fun redact(text: String): String {
        var output: StringBuilder? = null
        var copied = 0
        var quote = text.indexOf('"')
        while (quote >= 0) {
            val next = text.indexOf('"', quote + 1)
            if (next < 0) break
            val depth = backslashesBefore(text, quote)
            val start = if (next - quote <= maxKeyLength) valueStart(text, quote, next, depth) else -1
            val end = if (start < 0) -1 else valueEnd(text, start)
            if (end <= start) {
                quote = next
                continue
            }
            val escape = "\\".repeat(depth)
            val target = output ?: StringBuilder(text.length).also { output = it }
            target.append(text, copied, start)
                .append(escape).append('"')
                .append(replacement)
                .append(escape).append('"')
            copied = end
            quote = text.indexOf('"', end)
        }
        return output?.append(text, copied, text.length)?.toString() ?: text
    }

    private fun valueStart(
        text: String,
        openingQuote: Int,
        closingQuote: Int,
        depth: Int,
    ): Int {
        val keyEnd = closingQuote - depth
        if (keyEnd <= openingQuote + 1 || !isSensitive(text, openingQuote + 1, keyEnd)) return -1
        val colon = skipBlanks(text, closingQuote + 1)
        if (colon >= text.length || text[colon] != ':') return -1
        return skipBlanks(text, colon + 1).takeIf { it < text.length } ?: -1
    }

    private fun isSensitive(
        text: String,
        start: Int,
        end: Int,
    ): Boolean {
        if ((start until end).any { text[it] == '\\' }) return names.matches(unescaped(text.substring(start, end)))
        return names.matches(text, start, end)
    }

    private fun unescaped(key: String): String {
        val result = StringBuilder(key.length)
        var index = 0
        while (index < key.length) {
            val code = if (key.startsWith("\\u", index) && index + ESCAPED_LENGTH <= key.length) {
                key.substring(index + 2, index + ESCAPED_LENGTH).toIntOrNull(16)
            } else {
                null
            }
            result.append(code?.toChar() ?: key[index])
            index += if (code == null) 1 else ESCAPED_LENGTH
        }
        return result.toString()
    }

    private fun valueEnd(
        text: String,
        start: Int,
    ): Int {
        var quote = start
        while (quote < text.length && text[quote] == '\\') quote++
        return when {
            quote < text.length && text[quote] == '"' -> stringEnd(text, quote)
            text[start] == '{' || text[start] == '[' -> containerEnd(text, start)
            else -> literalEnd(text, start)
        }
    }

    private fun stringEnd(
        text: String,
        openingQuote: Int,
    ): Int {
        val depth = backslashesBefore(text, openingQuote)
        var quote = text.indexOf('"', openingQuote + 1)
        while (quote >= 0) {
            val count = minOf(backslashesBefore(text, quote), quote - openingQuote - 1)
            if (count % 2 == 0 || count % (2 * (depth + 1)) == depth) return quote + 1
            quote = text.indexOf('"', quote + 1)
        }
        return text.length
    }

    private fun containerEnd(
        text: String,
        start: Int,
    ): Int {
        var depth = 0
        var index = start
        while (index < text.length) {
            when (text[index]) {
                '{', '[' -> depth++
                '}', ']' -> depth--
                '"' -> {
                    index = stringEnd(text, index)
                    continue
                }
            }
            index++
            if (depth == 0) return index
        }
        return text.length
    }

    private fun literalEnd(
        text: String,
        start: Int,
    ): Int {
        var index = start
        while (index < text.length && (text[index].isLetterOrDigit() || text[index] in LITERAL_CHARACTERS)) index++
        return index
    }

    private fun backslashesBefore(
        text: String,
        index: Int,
    ): Int {
        var start = index
        while (start > 0 && text[start - 1] == '\\') start--
        return index - start
    }

    private fun skipBlanks(
        text: String,
        start: Int,
    ): Int {
        var index = start
        while (index < text.length && text[index].isWhitespace()) index++
        return index
    }
}
