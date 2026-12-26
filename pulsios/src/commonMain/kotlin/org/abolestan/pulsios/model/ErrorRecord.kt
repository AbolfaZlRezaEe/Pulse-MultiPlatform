package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

@Serializable
data class ErrorRecord(
    val domain: String,
    val code: Int,
    val description: String,
    val shortDescription: String,
    val decodingError: DecodingErrorRecord? = null,
)
