package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

@Serializable
data class BodyRecord(
    val fileName: String,
    val size: Long,
    val contentType: String?,
)
