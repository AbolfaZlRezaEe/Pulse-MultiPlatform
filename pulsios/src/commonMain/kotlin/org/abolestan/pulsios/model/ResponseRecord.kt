package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** Status code and headers of a response. */
@Serializable
data class ResponseRecord(
    val statusCode: Int,
    val headers: Map<String, String> = emptyMap(),
) {
    val contentType: String?
        get() = headers.entries.firstOrNull { it.key.equals("content-type", ignoreCase = true) }?.value
}
