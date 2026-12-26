package org.abolestan.pulsios.export

import org.abolestan.pulsios.format.isTextual
import org.abolestan.pulsios.model.NetworkTaskRecord

internal fun curlCommand(
    task: NetworkTaskRecord,
    requestBody: ByteArray?,
): String {
    val request = task.currentRequest ?: task.originalRequest
    val parts = mutableListOf("curl -v")
    parts += "-X ${request.method}"
    request.headers.entries.sortedBy { it.key.lowercase() }.forEach {
        parts += "-H \"${escaped(it.key)}: ${escaped(it.value)}\""
    }
    if (requestBody != null && requestBody.isNotEmpty() && isTextual(requestBody)) {
        parts += "-d \"${escaped(requestBody.decodeToString())}\""
    }
    parts += "\"${escaped(request.url)}\""
    return parts.joinToString(" \\\n\t")
}

private fun escaped(value: String): String = value
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("$", "\\$")
    .replace("`", "\\`")
