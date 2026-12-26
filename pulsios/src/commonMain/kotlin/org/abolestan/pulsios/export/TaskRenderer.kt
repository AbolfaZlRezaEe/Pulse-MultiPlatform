package org.abolestan.pulsios.export

import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.format.formatBody
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatDateTime
import org.abolestan.pulsios.format.formatDuration
import org.abolestan.pulsios.format.statusDescription
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_date
import org.abolestan.pulsios.resources.inspector_description
import org.abolestan.pulsios.resources.inspector_domain
import org.abolestan.pulsios.resources.inspector_code
import org.abolestan.pulsios.resources.inspector_duration
import org.abolestan.pulsios.resources.inspector_empty
import org.abolestan.pulsios.resources.inspector_error
import org.abolestan.pulsios.resources.inspector_events
import org.abolestan.pulsios.resources.inspector_fragment
import org.abolestan.pulsios.resources.inspector_host
import org.abolestan.pulsios.resources.inspector_options
import org.abolestan.pulsios.resources.inspector_password
import org.abolestan.pulsios.resources.inspector_path
import org.abolestan.pulsios.resources.inspector_port
import org.abolestan.pulsios.resources.inspector_query
import org.abolestan.pulsios.resources.inspector_request_body
import org.abolestan.pulsios.resources.inspector_request_headers
import org.abolestan.pulsios.resources.inspector_response_body
import org.abolestan.pulsios.resources.inspector_response_headers
import org.abolestan.pulsios.resources.inspector_scheme
import org.abolestan.pulsios.resources.inspector_status_pending
import org.abolestan.pulsios.resources.inspector_url_components
import org.abolestan.pulsios.resources.inspector_user
import org.jetbrains.compose.resources.getString

internal class TaskRenderer(
    private val readBody: (NetworkTaskRecord, Boolean) -> ByteArray?,
    private val streamEvents: (NetworkTaskRecord) -> List<StreamEventRecord>,
) {
    suspend fun summary(task: NetworkTaskRecord): TextDocument {
        val document = TextDocument()
        val request = task.currentRequest ?: task.originalRequest
        val status = if (task.state == TaskState.PENDING) {
            getString(Res.string.inspector_status_pending)
        } else {
            task.error?.shortDescription?.takeIf { task.response == null } ?: statusDescription(task.statusCode)
        }
        document.heading(status)
        document.line("${request.method} ${request.url}")
        document.heading(task.taskType.className)
        document.entry(getString(Res.string.inspector_host), UrlParts(request.url).host)
        document.entry(getString(Res.string.inspector_date), formatDateTime(task.createdAt))
        document.entry(getString(Res.string.inspector_duration), formatDuration(task.durationMillis, true))
        task.error?.let {
            document.heading(getString(Res.string.inspector_error))
            document.entry(getString(Res.string.inspector_domain), it.domain)
            document.entry(getString(Res.string.inspector_code), it.code.toString())
            document.entry(getString(Res.string.inspector_description), it.description)
        }
        return document
    }

    suspend fun request(task: NetworkTaskRecord): TextDocument {
        val document = summary(task)
        val request = task.currentRequest ?: task.originalRequest
        urlComponents(document, request.url)
        if (request.options.isNotEmpty()) {
            document.heading(getString(Res.string.inspector_options))
            request.options.forEach { document.entry(it.key, it.value) }
        }
        headers(document, getString(Res.string.inspector_request_headers), request.headers)
        return document
    }

    suspend fun full(task: NetworkTaskRecord): TextDocument {
        val document = request(task)
        body(
            document = document,
            title = getString(Res.string.inspector_request_body),
            data = readBody(task, true),
            contentType = task.requestBody?.contentType,
            size = task.requestBodySize,
        )
        task.response?.let { headers(document, getString(Res.string.inspector_response_headers), it.headers) }
        body(
            document = document,
            title = getString(Res.string.inspector_response_body),
            data = readBody(task, false),
            contentType = task.responseBody?.contentType ?: task.response?.contentType,
            size = task.responseBodySize,
        )
        task.stream?.let { stream ->
            val events = streamEvents(task)
            document.heading("${stream.protocol.title} ${getString(Res.string.inspector_events)} (${events.size})")
            document.content(streamTranscript(events))
        }
        return document
    }

    fun message(message: LogMessageRecord): TextDocument {
        val document = TextDocument()
        document.secondary("${formatDateTime(message.createdAt)} · ${message.level.name} · ${message.label}")
        document.line(message.text)
        val source = listOf(message.file, message.function).filter { it.isNotEmpty() }.joinToString(" ")
        if (source.isNotEmpty()) document.secondary("$source:${message.line}")
        message.metadata.entries.sortedBy { it.key }.forEach { document.entry(it.key, it.value) }
        return document
    }

    private suspend fun urlComponents(
        document: TextDocument,
        url: String,
    ) {
        val parts = UrlParts(url)
        document.heading(getString(Res.string.inspector_url_components))
        listOf(
            getString(Res.string.inspector_scheme) to parts.scheme,
            getString(Res.string.inspector_port) to parts.port,
            getString(Res.string.inspector_user) to parts.user,
            getString(Res.string.inspector_password) to parts.password,
            getString(Res.string.inspector_host) to parts.host,
            getString(Res.string.inspector_path) to parts.path,
            getString(Res.string.inspector_query) to parts.query,
            getString(Res.string.inspector_fragment) to parts.fragment,
        ).filter { it.second.isNotEmpty() }.forEach { document.entry(it.first, it.second) }
        if (parts.queryItems.isNotEmpty()) {
            document.heading(getString(Res.string.inspector_query))
            parts.queryItems.forEach { document.entry(it.first, it.second) }
        }
    }

    private suspend fun headers(
        document: TextDocument,
        title: String,
        headers: Map<String, String>,
    ) {
        document.heading("$title (${headers.size})")
        if (headers.isEmpty()) {
            document.secondary(getString(Res.string.inspector_empty))
        } else {
            headers.entries.sortedBy { it.key.lowercase() }.forEach { document.entry(it.key, it.value) }
        }
    }

    private fun body(
        document: TextDocument,
        title: String,
        data: ByteArray?,
        contentType: String?,
        size: Long,
    ) {
        if (data == null || data.isEmpty()) return
        document.heading("$title (${formatBytes(size)})")
        document.content(formatBody(data, contentType))
    }
}
