package org.abolestan.pulsios.display

import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatDuration
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.model.TaskType

internal class TaskFormatter(
    private val task: NetworkTaskRecord,
    private val delegate: InspectorDelegate,
) {
    private companion object {
        const val SEPARATOR = " · "
        const val HIDDEN_PASSWORD = "_"
    }

    fun joined(fields: List<TaskField>): String = fields.mapNotNull(::value).joinToString(SEPARATOR)

    fun value(field: TaskField): String? {
        val request = task.currentRequest ?: task.originalRequest
        return when (field) {
            TaskField.Method -> task.method
            TaskField.RequestSize -> formatBytes(task.requestBodySize)
            TaskField.ResponseSize -> formatBytes(
                if (task.taskType == TaskType.UPLOAD) task.requestBodySize else task.responseBodySize,
            ).takeIf { task.state == TaskState.SUCCESS }
            TaskField.ResponseContentType -> task.response?.contentType
            TaskField.Duration -> formatDuration(task.durationMillis).takeIf { task.state != TaskState.PENDING }
            TaskField.Host -> redacted(UrlParts(task.url).host, RedactionField.Host)
            TaskField.StatusCode -> task.response?.statusCode?.toString()
            TaskField.TaskType, TaskField.TaskDescription ->
                redacted(task.taskType.className, RedactionField.TaskDescription)
            is TaskField.RequestHeader ->
                redacted(header(request.headers, field.name), RedactionField.RequestHeader(field.name))
            is TaskField.ResponseHeader ->
                redacted(header(task.response?.headers.orEmpty(), field.name), RedactionField.ResponseHeader(field.name))
            is TaskField.Url -> redacted(url(field.components), RedactionField.Url)
            is TaskField.Custom -> redacted(field.value, RedactionField.Custom)
        }?.ifEmpty { null }
    }

    fun content(settings: ContentSettings): String? = when {
        settings.customText != null -> redacted(settings.customText, RedactionField.Custom)
        settings.isTaskDescriptionShown -> value(TaskField.TaskDescription)
        else -> redacted(url(settings.components), RedactionField.Url)
    }?.ifEmpty { null }

    private fun redacted(
        value: String?,
        field: RedactionField,
    ): String? = value?.let {
        delegate.redact(
            value = it,
            field = field,
            task = task,
        )
    }

    private fun header(
        headers: Map<String, String>,
        name: String,
    ): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    private fun url(components: Set<UrlComponent>): String {
        val parts = UrlParts(task.url)
        fun part(
            component: UrlComponent,
            value: String,
        ): String = value.takeIf { component in components }.orEmpty()

        val scheme = part(UrlComponent.SCHEME, parts.scheme)
        val user = part(UrlComponent.USER, parts.user)
        val password = part(UrlComponent.PASSWORD, parts.password)
        val host = part(UrlComponent.HOST, parts.host)
        val port = part(UrlComponent.PORT, parts.port)
        val query = part(UrlComponent.QUERY, parts.query)
        val fragment = part(UrlComponent.FRAGMENT, parts.fragment)
        return buildString {
            if (scheme.isNotEmpty()) append(scheme).append("://")
            append(user)
            if (password.isNotEmpty()) append(':').append(HIDDEN_PASSWORD)
            if (user.isNotEmpty() || password.isNotEmpty()) append('@')
            append(host)
            if (port.isNotEmpty()) append(':').append(port)
            append(part(UrlComponent.PATH, parts.path))
            if (query.isNotEmpty()) append('?').append(query)
            if (fragment.isNotEmpty()) append('#').append(fragment)
        }
    }
}
