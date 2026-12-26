package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

@Serializable
data class CodingKeyRecord(
    val name: String,
    val isIndex: Boolean = false,
)
