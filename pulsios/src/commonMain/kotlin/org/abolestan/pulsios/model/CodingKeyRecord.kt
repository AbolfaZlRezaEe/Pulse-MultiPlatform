package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** One step of the path to a value that failed to decode. */
@Serializable
data class CodingKeyRecord(
    val name: String,
    val isIndex: Boolean = false,
)
