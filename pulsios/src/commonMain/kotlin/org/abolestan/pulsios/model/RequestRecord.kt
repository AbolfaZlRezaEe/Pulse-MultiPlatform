package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** URL, method and headers of a request. */
@Serializable
data class RequestRecord(
    val url: String,
    val method: String,
    val headers: Map<String, String> = emptyMap(),
    val options: Map<String, String> = emptyMap(),
) {
    val contentType: String?
        get() = headers.entries.firstOrNull { it.key.equals("content-type", ignoreCase = true) }?.value
}
