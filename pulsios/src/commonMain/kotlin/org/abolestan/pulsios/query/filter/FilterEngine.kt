package org.abolestan.pulsios.query.filter

import org.abolestan.pulsios.query.ConsoleFilters
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.TaskState

internal class FilterEngine(
    private val filters: ConsoleFilters,
    private val sessions: Set<String>,
    private val isOnlyErrors: Boolean = false,
) {
    private val customFilters = if (isActive(FilterSection.CUSTOM)) {
        filters.customFilters.filter { it.isEnabled && it.value.isNotEmpty() }
    } else {
        emptyList()
    }
    private val matchers = customFilters.map { it to TextMatcher(it.value, it.options) }
    private val statusCodes = ValueRange(
        minimum = filters.statusMin,
        maximum = filters.statusMax,
        multiplier = 1,
    )
    private val durations = ValueRange(
        minimum = filters.durationMin,
        maximum = filters.durationMax,
        multiplier = filters.durationUnit.millis,
    )
    private val responseSizes = ValueRange(
        minimum = filters.responseSizeMin,
        maximum = filters.responseSizeMax,
        multiplier = filters.responseSizeUnit.bytes,
    )
    private val requestSizes = ValueRange(
        minimum = filters.requestSizeMin,
        maximum = filters.requestSizeMax,
        multiplier = filters.requestSizeUnit.bytes,
    )

    fun matches(entry: InspectorEntry): Boolean {
        if (sessions.isNotEmpty() && entry.sessionId !in sessions) return false
        if (!matchesTime(entry.createdAt)) return false
        return when (entry) {
            is InspectorEntry.Task -> matchesTask(entry.task)
            is InspectorEntry.Message -> matchesMessage(entry.message)
        }
    }

    private fun isActive(section: FilterSection): Boolean = section !in filters.disabledSections

    private fun matchesTime(time: Long): Boolean {
        if (!isActive(FilterSection.TIME)) return true
        val start = filters.startDate
        val end = filters.endDate
        return (start == null || time >= start) && (end == null || time <= end)
    }

    private fun matchesTask(task: NetworkTaskRecord): Boolean {
        if (isOnlyErrors && task.state != TaskState.FAILURE) return false
        if (isActive(FilterSection.RESPONSE) && !matchesResponse(task)) return false
        if (isActive(FilterSection.REQUEST)) {
            if (filters.method != null && !task.method.equals(filters.method, ignoreCase = true)) return false
            if (task.requestBodySize !in requestSizes) return false
        }
        if (isActive(FilterSection.HOSTS) && filters.hosts.isNotEmpty() && UrlParts(task.url).host !in filters.hosts) {
            return false
        }
        if (isActive(FilterSection.ADVANCED) && !matchesAdvanced(task)) return false
        return matchesCustom { field -> values(task, field) }
    }

    private fun matchesResponse(task: NetworkTaskRecord): Boolean {
        if (task.statusCode.toLong() !in statusCodes) return false
        if (task.durationMillis !in durations) return false
        if (task.responseBodySize !in responseSizes) return false
        if (filters.contentType == ContentTypeFilter.ANY) return true
        return task.response?.contentType.orEmpty().contains(filters.contentType.value, ignoreCase = true)
    }

    private fun matchesAdvanced(task: NetworkTaskRecord): Boolean {
        if (filters.taskType != null && task.taskType != filters.taskType) return false
        if (filters.streamProtocol != null && task.stream?.protocol != filters.streamProtocol) return false
        if (filters.state != null && task.state != filters.state) return false
        if (filters.source == SourceFilter.NETWORK && task.isFromCache) return false
        if (filters.source == SourceFilter.CACHE && !task.isFromCache) return false
        return !filters.isRedirectOnly || (task.metrics?.redirectCount ?: 0) > 0
    }

    private fun matchesMessage(message: LogMessageRecord): Boolean {
        if (isOnlyErrors && message.level < LogLevel.ERROR) return false
        if (isActive(FilterSection.LEVELS) && message.level !in filters.levels) return false
        if (isActive(FilterSection.LABELS) && !matchesLabel(message.label)) return false
        return matchesCustom { field ->
            when (field) {
                CustomField.LEVEL -> message.level.name
                CustomField.LABEL -> message.label
                CustomField.MESSAGE -> message.text
                else -> null
            }
        }
    }

    private fun matchesLabel(label: String): Boolean =
        label !in filters.hiddenLabels && (filters.labels.isEmpty() || label in filters.labels)

    private fun matchesCustom(value: (CustomField) -> String?): Boolean {
        if (matchers.isEmpty()) return true
        val results = matchers.mapNotNull { (filter, matcher) ->
            value(filter.field)?.let { matcher.matches(it) != filter.isInverted }
        }
        if (results.isEmpty()) return true
        return if (filters.isAnyCustomFilter) results.any { it } else results.all { it }
    }

    private fun values(
        task: NetworkTaskRecord,
        field: CustomField,
    ): String? = when (field) {
        CustomField.URL -> task.url
        CustomField.HOST -> UrlParts(task.url).host
        CustomField.PATH -> UrlParts(task.url).path
        CustomField.METHOD -> task.method
        CustomField.STATUS_CODE -> task.statusCode.toString()
        CustomField.ERROR_CODE -> task.error?.code?.toString().orEmpty()
        CustomField.ERROR_DOMAIN -> task.error?.domain.orEmpty()
        CustomField.TASK_DESCRIPTION -> task.taskType.className
        CustomField.REQUEST_HEADERS -> headerText((task.currentRequest ?: task.originalRequest).headers)
        CustomField.RESPONSE_HEADERS -> headerText(task.response?.headers.orEmpty())
        CustomField.LEVEL, CustomField.LABEL, CustomField.MESSAGE -> null
    }

    private fun headerText(headers: Map<String, String>): String =
        headers.entries.joinToString("\n") { "${it.key}: ${it.value}" }
}
