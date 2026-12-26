package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/**
 * A stored body. Read its bytes with `InspectorStore.readBody(sessionId, fileName)`.
 *
 * @property size stored size in bytes.
 */
@Serializable
data class BodyRecord(
    val fileName: String,
    val size: Long,
    val contentType: String?,
)
