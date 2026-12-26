package org.abolestan.pulsios.redaction

internal class LogTextScanner(
    private val names: SensitiveNames,
    private val replacement: String,
    private val masksCodes: Boolean,
    private val masksPatterns: Boolean,
) {
    private companion object {
        const val JWT_PREFIX = "eyJ"
        const val JWT_MIN_LENGTH = 20
        const val BEARER = "bearer "
        const val CODE_NAME = "code"
        const val CODE_MIN_LENGTH = 4
        const val VALUE_TERMINATORS = ",;&)}]\"'<>"
        const val TOKEN_SYMBOLS = "._~+/=-"
        const val EMAIL_SYMBOLS = "._%+-"
        const val DOMAIN_SYMBOLS = ".-"
        val LITERALS = setOf("true", "false", "null")
    }

    fun redact(text: String): String {
        var output: StringBuilder? = null
        var copied = 0
        var index = 0
        while (index < text.length) {
            val range = sensitiveRange(text, index, copied)
            if (range == null) {
                index++
                continue
            }
            val target = output ?: StringBuilder(text.length).also { output = it }
            target.append(text, copied, range.first).append(replacement)
            copied = range.last + 1
            index = copied
        }
        return output?.append(text, copied, text.length)?.toString() ?: text
    }

    private fun sensitiveRange(
        text: String,
        index: Int,
        copied: Int,
    ): IntRange? {
        val character = text[index]
        return when {
            character == '=' || character == ':' -> assignedValue(text, index)
            !masksPatterns -> null
            character == '@' -> email(text, index, copied)
            character == 'e' && text.startsWith(JWT_PREFIX, index) -> jwt(text, index)
            character == 'b' || character == 'B' -> bearer(text, index)
            else -> null
        }
    }

    private fun assignedValue(
        text: String,
        separator: Int,
    ): IntRange? {
        var nameStart = separator
        while (nameStart > 0 && isNameCharacter(text[nameStart - 1])) nameStart--
        if (nameStart == separator) return null
        val isNamed = names.matches(text, nameStart, separator)
        val isCode = !isNamed && masksCodes &&
            text.substring(nameStart, separator).equals(CODE_NAME, ignoreCase = true)
        if (!isNamed && !isCode) return null
        var start = separator + 1
        if (text[separator] == ':' && start < text.length && text[start] == ' ') start++
        var end = start
        while (end < text.length && !text[end].isWhitespace() && text[end] !in VALUE_TERMINATORS) end++
        val value = text.substring(start, end)
        val isIgnored = value.isEmpty() || value in LITERALS || value == replacement ||
            isCode && (value.length < CODE_MIN_LENGTH || value.any { !it.isDigit() })
        return if (isIgnored) null else start until end
    }

    private fun email(
        text: String,
        at: Int,
        copied: Int,
    ): IntRange? {
        var start = at
        while (start > copied && (isAsciiAlphanumeric(text[start - 1]) || text[start - 1] in EMAIL_SYMBOLS)) start--
        var end = at + 1
        while (end < text.length && (isAsciiAlphanumeric(text[end]) || text[end] in DOMAIN_SYMBOLS)) end++
        while (end > at && text[end - 1] in DOMAIN_SYMBOLS) end--
        val domain = text.substring(at + 1, maxOf(end, at + 1))
        val ending = domain.substringAfterLast('.', "")
        return if (start < at && ending.length > 1 && ending.all { it.isLetter() }) start until end else null
    }

    private fun jwt(
        text: String,
        start: Int,
    ): IntRange? {
        if (!isBoundary(text, start)) return null
        val end = tokenEnd(text, start)
        return if (end - start >= JWT_MIN_LENGTH) start until end else null
    }

    private fun bearer(
        text: String,
        index: Int,
    ): IntRange? {
        if (!text.startsWith(BEARER, index, ignoreCase = true) || !isBoundary(text, index)) return null
        val start = index + BEARER.length
        val end = tokenEnd(text, start)
        return if (end > start) start until end else null
    }

    private fun tokenEnd(
        text: String,
        start: Int,
    ): Int {
        var end = start
        while (end < text.length && (isAsciiAlphanumeric(text[end]) || text[end] in TOKEN_SYMBOLS)) end++
        return end
    }

    private fun isBoundary(
        text: String,
        index: Int,
    ): Boolean = index == 0 || !text[index - 1].isLetterOrDigit()

    private fun isNameCharacter(character: Char): Boolean =
        isAsciiAlphanumeric(character) || character == '_' || character == '-'

    private fun isAsciiAlphanumeric(character: Char): Boolean =
        character in 'a'..'z' || character in 'A'..'Z' || character in '0'..'9'
}
