package org.abolestan.pulsios.query

import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.format.formatDateTime
import org.abolestan.pulsios.format.statusDescription
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_status_failure
import org.abolestan.pulsios.resources.inspector_status_pending
import org.abolestan.pulsios.resources.inspector_status_success
import org.jetbrains.compose.resources.StringResource

private const val NO_VALUE = "–"

internal fun sorted(
    entries: List<InspectorEntry>,
    key: SortKey,
    isAscending: Boolean,
): List<InspectorEntry> {
    val comparator = compareBy<InspectorEntry> {
        val task = (it as? InspectorEntry.Task)?.task
        when (key) {
            SortKey.DATE -> it.createdAt
            SortKey.DURATION -> task?.durationMillis ?: 0
            SortKey.REQUEST_SIZE -> task?.requestBodySize ?: 0
            SortKey.RESPONSE_SIZE -> task?.responseBodySize ?: 0
            SortKey.LEVEL -> (it as? InspectorEntry.Message)?.message?.level?.ordinal?.toLong() ?: 0
        }
    }.thenBy { it.createdAt }
    val ascending = entries.sortedWith(comparator)
    return if (isAscending) ascending else ascending.asReversed()
}

internal fun grouped(
    entries: List<InspectorEntry>,
    key: GroupKey,
    sessions: List<SessionRecord>,
): List<EntrySection> {
    val sessionDates = sessions.associate { it.id to it.createdAt }
    val groups = entries.groupBy { groupValue(it, key, sessionDates) }
    val ordered = groups.entries.sortedWith(compareBy { it.key })
    val result = ordered.map { (value, items) ->
        val title = if (key == GroupKey.SESSION) formatDateTime(sessionDates[items.first().sessionId] ?: 0) else value
        EntrySection(
            id = value,
            title = title.ifEmpty { NO_VALUE },
            titleResource = (items.first() as? InspectorEntry.Task)?.takeIf { key == GroupKey.STATE }
                ?.let { stateTitle(it.task.state) },
            entries = items,
        )
    }
    return if (key == GroupKey.ERROR_CODE || key == GroupKey.SESSION) result.reversed() else result
}

private fun stateTitle(state: TaskState): StringResource = when (state) {
    TaskState.PENDING -> Res.string.inspector_status_pending
    TaskState.SUCCESS -> Res.string.inspector_status_success
    TaskState.FAILURE -> Res.string.inspector_status_failure
}

private fun groupValue(
    entry: InspectorEntry,
    key: GroupKey,
    sessionDates: Map<String, Long>,
): String {
    if (key == GroupKey.SESSION) return (sessionDates[entry.sessionId] ?: 0).toString().padStart(20, '0')
    return when (entry) {
        is InspectorEntry.Task -> {
            val task = entry.task
            when (key) {
                GroupKey.URL -> task.url
                GroupKey.HOST -> UrlParts(task.url).host
                GroupKey.METHOD -> task.method
                GroupKey.TASK_TYPE -> task.taskType.className
                GroupKey.STATUS_CODE -> if (task.response == null) "" else statusDescription(task.statusCode)
                GroupKey.ERROR_CODE -> task.error?.code?.toString().orEmpty()
                GroupKey.STATE -> task.state.name
                GroupKey.CONTENT_TYPE -> task.response?.contentType?.substringBefore(';').orEmpty()
                else -> ""
            }
        }
        is InspectorEntry.Message -> when (key) {
            GroupKey.LABEL -> entry.message.label
            GroupKey.FILE -> entry.message.file.substringAfterLast('/')
            GroupKey.LEVEL -> entry.message.level.name.lowercase().replaceFirstChar { it.uppercase() }
            else -> ""
        }
    }
}
