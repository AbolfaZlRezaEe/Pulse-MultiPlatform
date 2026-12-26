package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** Why a request failed. [decodingError] is set for decoding failures. */
@Serializable
data class ErrorRecord(
    val domain: String,
    val code: Int,
    val description: String,
    val shortDescription: String,
    val decodingError: DecodingErrorRecord? = null,
)
