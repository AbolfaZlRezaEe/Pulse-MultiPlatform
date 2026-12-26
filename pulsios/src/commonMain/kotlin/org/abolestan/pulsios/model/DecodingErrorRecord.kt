package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** A decoding error reported with `Pulsios.reportDecodingFailure`. */
@Serializable
data class DecodingErrorRecord(
    val kind: DecodingErrorKind,
    val path: List<CodingKeyRecord> = emptyList(),
    val description: String = "",
    val type: String = "",
    val key: String = "",
) {
    companion object {
        const val DOMAIN = "DecodingError"
    }

    val formattedPath: String
        get() = path.joinToString(".") { it.name }

    override fun toString(): String {
        val subject = when (kind) {
            DecodingErrorKind.TYPE_MISMATCH, DecodingErrorKind.VALUE_NOT_FOUND -> "type: \"$type\", "
            DecodingErrorKind.KEY_NOT_FOUND -> "key: \"$key\", "
            DecodingErrorKind.DATA_CORRUPTED -> ""
            DecodingErrorKind.UNKNOWN -> return "$DOMAIN.${kind.label}"
        }
        return "$DOMAIN.${kind.label}(${subject}path: \"$formattedPath\", \"$description\")"
    }
}
