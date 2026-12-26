package org.abolestan.pulsios.redaction

import org.abolestan.pulsios.format.percentDecode
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord

internal class RedactionEngine(
    val rules: RedactionRules,
    builtInHeaders: SensitiveNames,
    builtInFields: SensitiveNames,
) {
    private companion object {
        const val CONTENT_TYPE_FORM = "application/x-www-form-urlencoded"
        const val CONTENT_TYPE_MULTIPART = "multipart/"
        const val PART_HEADERS_END = "\r\n\r\n"
        const val PART_BOUNDARY = "\r\n--"
        const val PART_BOUNDARY_OFFSET = 2
        const val QUERY_VALUE_TERMINATORS = "\"'<>&#\\"
        const val ESCAPED_AMPERSAND = "\\u0026"
        const val SCHEME_SEPARATOR = "://"
        const val USER_INFO_TERMINATORS = "@/?#\"'<>\\"
        const val PART_NAME = "name=\""
        const val HEADER_PREFIXES = " \t>-"
        const val BYTE_MASK = 0xff
        val QUERY_SEPARATORS = listOf("?", "&", "#", "&amp;", ESCAPED_AMPERSAND)
        val OPAQUE_CONTENT_TYPES = listOf("image/", "video/", "audio/", "font/", "application/pdf")
    }

    private val patterns = rules.patterns.toList()
    private val sensitiveHeaders = names(
        builtIn = builtInHeaders.takeIf { rules.builtInHeaders },
        added = rules.headers,
    )
    private val sensitiveFields = names(
        builtIn = builtInFields.takeIf { rules.builtInFields },
        added = rules.fields,
    )
    private val fieldScanner = SensitiveFieldScanner(sensitiveFields, Redactor.PRIVATE_VALUE)
    private val logTextScanner = LogTextScanner(
        names = names(
            builtIn = SensitiveNames(Redactor.SENSITIVE_FIELDS - "code").takeIf { rules.builtInFields },
            added = rules.fields,
        ),
        replacement = Redactor.PRIVATE_VALUE,
        masksCodes = rules.builtInFields,
        masksPatterns = rules.builtInPatterns,
    )

    private fun names(
        builtIn: SensitiveNames?,
        added: Set<String>,
    ): SensitiveNames {
        val own = SensitiveNames(
            names = added,
            suffixes = emptySet(),
        )
        return builtIn?.plus(own) ?: own
    }

    fun url(url: String): String = masked(
        text = queryItems(userInfoInText(url)),
        replacement = Redactor.PRIVATE_QUERY_VALUE,
    )

    private fun queryItems(url: String): String {
        val address = url.substringBefore('#')
        val query = address.substringAfter('?', "")
        val redacted = if (query.isEmpty()) {
            address
        } else {
            address.substringBefore('?') + "?" + pairs(query, Redactor.PRIVATE_QUERY_VALUE)
        }
        return if ('#' in url) redacted + queryItemsInText("#" + url.substringAfter('#')) else redacted
    }

    fun headers(headers: Map<String, String>): Map<String, String> = headers.mapValues { (name, value) ->
        if (sensitiveHeaders.matches(name)) Redactor.PRIVATE_VALUE else masked(queryItemsInText(userInfoInText(value)))
    }

    fun request(request: RequestRecord): RequestRecord = request.copy(
        url = url(request.url),
        headers = headers(request.headers),
    )

    fun response(response: ResponseRecord): ResponseRecord = response.copy(headers = headers(response.headers))

    fun body(
        data: ByteArray,
        contentType: String?,
    ): ByteArray {
        val type = contentType.orEmpty().lowercase()
        if (OPAQUE_CONTENT_TYPES.any(type::startsWith)) return data
        val text = CharArray(data.size) { (data[it].toInt() and BYTE_MASK).toChar() }.concatToString()
        val redacted = when {
            type.startsWith(CONTENT_TYPE_FORM) -> pairs(text, Redactor.PRIVATE_VALUE)
            type.startsWith(CONTENT_TYPE_MULTIPART) -> fieldScanner.redact(multipart(text))
            else -> fieldScanner.redact(queryItemsInText(userInfoInText(text)))
        }
        val result = if (redacted == text) data else bytes(redacted)
        return maskedBody(result)
    }

    fun text(text: String): String =
        masked(logTextScanner.redact(fieldScanner.redact(queryItemsInText(userInfoInText(headerLines(text))))))

    fun metadata(values: Map<String, String>): Map<String, String> = values.mapValues { (name, value) ->
        if (sensitiveFields.matches(name)) Redactor.PRIVATE_VALUE else text(value)
    }

    private fun bytes(text: String): ByteArray = ByteArray(text.length) { text[it].code.toByte() }

    private fun maskedBody(data: ByteArray): ByteArray {
        if (patterns.isEmpty()) return data
        val utf8 = runCatching { data.decodeToString(throwOnInvalidSequence = true) }.getOrNull()
        val text = utf8 ?: CharArray(data.size) { (data[it].toInt() and BYTE_MASK).toChar() }.concatToString()
        val result = masked(text)
        return when {
            result == text -> data
            utf8 != null -> result.encodeToByteArray()
            else -> bytes(result)
        }
    }

    private fun masked(
        text: String,
        replacement: String = Redactor.PRIVATE_VALUE,
    ): String = patterns.fold(text) { current, pattern ->
        pattern.replace(current) { if (it.value.isEmpty()) "" else replacement }
    }

    private fun userInfoInText(text: String): String {
        if (!rules.builtInPatterns) return text
        var output: StringBuilder? = null
        var copied = 0
        var separator = text.indexOf(SCHEME_SEPARATOR)
        while (separator >= 0) {
            val start = separator + SCHEME_SEPARATOR.length
            var end = start
            while (end < text.length && isUserInfoCharacter(text[end])) end++
            if (end < text.length && text[end] == '@' && end > start) {
                val target = output ?: StringBuilder(text.length).also { output = it }
                target.append(text, copied, start).append(Redactor.PRIVATE_QUERY_VALUE)
                copied = end
            }
            separator = text.indexOf(SCHEME_SEPARATOR, start)
        }
        return output?.append(text, copied, text.length)?.toString() ?: text
    }

    private fun isUserInfoCharacter(char: Char): Boolean =
        !char.isWhitespace() && char !in USER_INFO_TERMINATORS

    private fun headerLines(text: String): String {
        if (':' !in text) return text
        var output: StringBuilder? = null
        var copied = 0
        var lineStart = 0
        while (lineStart < text.length) {
            val lineEnd = text.indexOf('\n', lineStart).takeIf { it >= 0 } ?: text.length
            val valueStart = sensitiveHeaderValueStart(text, lineStart, lineEnd)
            if (valueStart in 0 until lineEnd) {
                val target = output ?: StringBuilder(text.length).also { output = it }
                target.append(text, copied, valueStart).append(Redactor.PRIVATE_VALUE)
                copied = lineEnd
            }
            lineStart = lineEnd + 1
        }
        return output?.append(text, copied, text.length)?.toString() ?: text
    }

    private fun sensitiveHeaderValueStart(
        text: String,
        lineStart: Int,
        lineEnd: Int,
    ): Int {
        var index = lineStart
        while (index < lineEnd && text[index] in HEADER_PREFIXES) index++
        val nameStart = index
        while (index < lineEnd && isNameCharacter(text[index])) index++
        val colon = skipBlanks(text, index, lineEnd)
        if (colon >= lineEnd || text[colon] != ':' || !sensitiveHeaders.matches(text, nameStart, index)) return -1
        return skipBlanks(text, colon + 1, lineEnd)
    }

    private fun isNameCharacter(char: Char): Boolean = char.isLetterOrDigit() || char == '-' || char == '_'

    private fun skipBlanks(
        text: String,
        start: Int,
        end: Int,
    ): Int {
        var index = start
        while (index < end && (text[index] == ' ' || text[index] == '\t')) index++
        return index
    }

    private fun multipart(text: String): String {
        var output: StringBuilder? = null
        var copied = 0
        var headersEnd = text.indexOf(PART_HEADERS_END)
        var partStart = 0
        while (headersEnd >= 0) {
            val valueStart = headersEnd + PART_HEADERS_END.length
            val valueEnd = text.indexOf(PART_BOUNDARY, headersEnd + PART_BOUNDARY_OFFSET).takeIf { it >= 0 } ?: text.length
            val headers = text.substring(partStart, headersEnd)
            if (sensitiveFields.matches(headers.substringAfter(PART_NAME, "").substringBefore('"'))) {
                val target = output ?: StringBuilder(text.length).also { output = it }
                target.append(text, copied, valueStart).append(Redactor.PRIVATE_VALUE)
                copied = maxOf(valueStart, valueEnd)
            }
            partStart = valueEnd
            headersEnd = text.indexOf(PART_HEADERS_END, maxOf(valueStart, valueEnd))
        }
        return output?.append(text, copied, text.length)?.toString() ?: text
    }

    private fun queryItemsInText(text: String): String {
        var output: StringBuilder? = null
        var copied = 0
        var equals = text.indexOf('=')
        while (equals >= 0) {
            var next = equals + 1
            if (isSensitiveQueryItem(text, equals)) {
                var valueEnd = equals + 1
                while (valueEnd < text.length && isQueryValueCharacter(text[valueEnd])) valueEnd++
                next = valueEnd
                if (valueEnd > equals + 1) {
                    val target = output ?: StringBuilder(text.length).also { output = it }
                    target.append(text, copied, equals + 1).append(Redactor.PRIVATE_QUERY_VALUE)
                    copied = valueEnd
                }
            }
            equals = text.indexOf('=', next)
        }
        return output?.append(text, copied, text.length)?.toString() ?: text
    }

    private fun isSensitiveQueryItem(
        text: String,
        equals: Int,
    ): Boolean {
        var nameStart = equals
        while (nameStart > 0 && isNameCharacter(text[nameStart - 1])) nameStart--
        val start = if (text.startsWith(ESCAPED_AMPERSAND, nameStart - 1)) {
            nameStart + ESCAPED_AMPERSAND.length - 1
        } else {
            nameStart
        }
        return start < equals && sensitiveFields.matches(text, start, equals) &&
            QUERY_SEPARATORS.any { separator -> text.startsWith(separator, start - separator.length) }
    }

    private fun isQueryValueCharacter(char: Char): Boolean =
        !char.isWhitespace() && char !in QUERY_VALUE_TERMINATORS

    private fun pairs(
        query: String,
        replacement: String,
    ): String = query.split('&').joinToString("&") { item ->
        val name = item.substringBefore('=')
        if ('=' in item && sensitiveFields.matches(percentDecode(name))) "$name=$replacement" else item
    }
}
