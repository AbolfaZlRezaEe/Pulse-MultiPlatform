package org.abolestan.pulse.redaction

import org.abolestan.pulse.format.percentDecode
import org.abolestan.pulse.model.RequestRecord
import org.abolestan.pulse.model.ResponseRecord

class Redactor(
    private val sensitiveHeaders: SensitiveNames = SensitiveNames(SENSITIVE_HEADERS),
    private val sensitiveFields: SensitiveNames = SensitiveNames(SENSITIVE_FIELDS),
) {
    companion object {
        const val PRIVATE_VALUE = "<private>"
        const val PRIVATE_QUERY_VALUE = "private"
        private const val CONTENT_TYPE_FORM = "application/x-www-form-urlencoded"
        private const val CONTENT_TYPE_MULTIPART = "multipart/"
        private const val PART_HEADERS_END = "\r\n\r\n"
        private const val PART_BOUNDARY = "\r\n--"
        private const val PART_BOUNDARY_OFFSET = 2
        private const val QUERY_VALUE_TERMINATORS = "\"'<>&#\\"
        private const val ESCAPED_AMPERSAND = "\\u0026"
        private const val SCHEME_SEPARATOR = "://"
        private const val USER_INFO_TERMINATORS = "@/?#\"'<>\\"
        private const val PART_NAME = "name=\""
        private const val HEADER_PREFIXES = " \t>-"
        private const val BYTE_MASK = 0xff
        private val QUERY_SEPARATORS = listOf("?", "&", "#", "&amp;", ESCAPED_AMPERSAND)
        private val OPAQUE_CONTENT_TYPES = listOf("image/", "video/", "audio/", "font/", "application/pdf")

        val SENSITIVE_HEADERS = setOf(
            "authorization",
            "proxy-authorization",
            "cookie",
            "set-cookie",
            "x-api-key",
            "x-auth-token",
            "x-access-token",
        )

        val SENSITIVE_FIELDS = setOf(
            "token",
            "code",
            "otp",
            "otp_code",
            "sms_code",
            "verification_code",
            "password",
            "secret",
            "phone",
            "phone_number",
            "mobile",
            "mobile_number",
            "email",
            "national_code",
            "national_id",
            "card_number",
        )
    }

    private val fieldScanner = SensitiveFieldScanner(sensitiveFields, PRIVATE_VALUE)
    private val logTextScanner = LogTextScanner(
        names = SensitiveNames(SENSITIVE_FIELDS - "code"),
        replacement = PRIVATE_VALUE,
    )

    fun url(url: String): String = queryItems(userInfoInText(url))

    private fun queryItems(url: String): String {
        val queryStart = url.indexOf('?')
        if (queryStart < 0) return url
        val fragmentStart = url.indexOf('#', queryStart).takeIf { it >= 0 } ?: url.length
        val query = url.substring(queryStart + 1, fragmentStart)
        return url.substring(0, queryStart + 1) + pairs(query, PRIVATE_QUERY_VALUE) +
            url.substring(fragmentStart)
    }

    fun headers(headers: Map<String, String>): Map<String, String> = headers.mapValues { (name, value) ->
        if (sensitiveHeaders.matches(name)) PRIVATE_VALUE else queryItemsInText(userInfoInText(value))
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
            type.startsWith(CONTENT_TYPE_FORM) -> pairs(text, PRIVATE_VALUE)
            type.startsWith(CONTENT_TYPE_MULTIPART) -> multipart(text)
            else -> fieldScanner.redact(queryItemsInText(userInfoInText(text)))
        }
        return if (redacted == text) data else ByteArray(redacted.length) { redacted[it].code.toByte() }
    }

    fun text(text: String): String =
        logTextScanner.redact(fieldScanner.redact(queryItemsInText(userInfoInText(headerLines(text)))))

    fun metadata(values: Map<String, String>): Map<String, String> = values.mapValues { (name, value) ->
        if (sensitiveFields.matches(name)) PRIVATE_VALUE else text(value)
    }

    private fun userInfoInText(text: String): String {
        var output: StringBuilder? = null
        var copied = 0
        var separator = text.indexOf(SCHEME_SEPARATOR)
        while (separator >= 0) {
            val start = separator + SCHEME_SEPARATOR.length
            var end = start
            while (end < text.length && isUserInfoCharacter(text[end])) end++
            if (end < text.length && text[end] == '@' && end > start) {
                val target = output ?: StringBuilder(text.length).also { output = it }
                target.append(text, copied, start).append(PRIVATE_QUERY_VALUE)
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
                target.append(text, copied, valueStart).append(PRIVATE_VALUE)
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
                target.append(text, copied, valueStart).append(PRIVATE_VALUE)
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
                    target.append(text, copied, equals + 1).append(PRIVATE_QUERY_VALUE)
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
