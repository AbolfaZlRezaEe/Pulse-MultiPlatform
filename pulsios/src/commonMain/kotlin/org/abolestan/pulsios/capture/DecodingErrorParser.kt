package org.abolestan.pulsios.capture

import org.abolestan.pulsios.model.CodingKeyRecord
import org.abolestan.pulsios.model.DecodingErrorKind
import org.abolestan.pulsios.model.DecodingErrorRecord

internal class DecodingErrorParser {
    private companion object {
        const val INPUT_MARKER = "JSON input:"
        const val CAUSE_LIMIT = 5
        val PATH = Regex("""at path:? (\$\S*)""")
        val PATH_KEY = Regex("""\[(\d+)]|\['([^']*)']|\.([^.\[]+)""")
        val MISSING_FIELD = Regex("""Fields? '?\[?([^',\]]+)""")
        val EXPECTED_TYPE = Regex("""type '([^']+)'|as '([^']+)'|Expected ([^,.']+)""")
    }

    fun parse(cause: Throwable): DecodingErrorRecord {
        val message = messages(cause).firstOrNull { PATH.containsMatchIn(it) || isMissing(it) }
            ?: messages(cause).lastOrNull().orEmpty()
        val description = message.substringBefore(INPUT_MARKER).trim().trimEnd('.')
        return DecodingErrorRecord(
            kind = kind(description),
            path = path(description),
            description = description,
            type = EXPECTED_TYPE.find(description)?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.trim().orEmpty(),
            key = if (isMissing(description)) MISSING_FIELD.find(description)?.groupValues?.get(1).orEmpty() else "",
        )
    }

    private fun messages(cause: Throwable): List<String> =
        generateSequence(cause) { it.cause }.take(CAUSE_LIMIT).mapNotNull { it.message }.toList()

    private fun isMissing(message: String): Boolean = "missing" in message && MISSING_FIELD.containsMatchIn(message)

    private fun kind(message: String): DecodingErrorKind = when {
        isMissing(message) -> DecodingErrorKind.KEY_NOT_FOUND
        "'null'" in message || "null literal" in message -> DecodingErrorKind.VALUE_NOT_FOUND
        "EOF" in message || "end of input" in message -> DecodingErrorKind.DATA_CORRUPTED
        "Expected" in message || "Failed to parse" in message -> DecodingErrorKind.TYPE_MISMATCH
        else -> DecodingErrorKind.DATA_CORRUPTED
    }

    private fun path(message: String): List<CodingKeyRecord> {
        val path = PATH.find(message)?.groupValues?.get(1) ?: return emptyList()
        return PATH_KEY.findAll(path).map { match ->
            val (index, quoted, name) = match.destructured
            CodingKeyRecord(
                name = index.ifEmpty { quoted.ifEmpty { name } },
                isIndex = index.isNotEmpty(),
            )
        }.toList()
    }
}
