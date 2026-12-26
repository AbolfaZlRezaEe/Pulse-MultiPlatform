package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** Why a response could not be decoded. */
@Serializable
enum class DecodingErrorKind(
    val label: String,
    val code: Int,
) {
    TYPE_MISMATCH("typeMismatch", 4864),
    VALUE_NOT_FOUND("valueNotFound", 4865),
    KEY_NOT_FOUND("keyNotFound", 4865),
    DATA_CORRUPTED("dataCorrupted", 4864),
    UNKNOWN("unknown", 4864),
}
