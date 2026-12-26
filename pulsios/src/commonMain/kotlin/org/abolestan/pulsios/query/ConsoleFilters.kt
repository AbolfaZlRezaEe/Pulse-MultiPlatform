package org.abolestan.pulsios.query

import org.abolestan.pulsios.query.filter.ContentTypeFilter
import org.abolestan.pulsios.query.filter.SizeUnit
import org.abolestan.pulsios.query.filter.CustomFilter
import org.abolestan.pulsios.query.filter.DurationUnit
import org.abolestan.pulsios.query.filter.FilterSection
import org.abolestan.pulsios.query.filter.SourceFilter
import kotlinx.serialization.Serializable
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.stream.StreamProtocol
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.model.TaskType

@Serializable
internal data class ConsoleFilters(
    val statusMin: String = "",
    val statusMax: String = "",
    val durationMin: String = "",
    val durationMax: String = "",
    val durationUnit: DurationUnit = DurationUnit.SECONDS,
    val responseSizeMin: String = "",
    val responseSizeMax: String = "",
    val responseSizeUnit: SizeUnit = SizeUnit.KILOBYTES,
    val contentType: ContentTypeFilter = ContentTypeFilter.ANY,
    val method: String? = null,
    val requestSizeMin: String = "",
    val requestSizeMax: String = "",
    val requestSizeUnit: SizeUnit = SizeUnit.KILOBYTES,
    val customFilters: List<CustomFilter> = emptyList(),
    val isAnyCustomFilter: Boolean = false,
    val hosts: Set<String> = emptySet(),
    val taskType: TaskType? = null,
    val streamProtocol: StreamProtocol? = null,
    val state: TaskState? = null,
    val source: SourceFilter = SourceFilter.ANY,
    val isRedirectOnly: Boolean = false,
    val startDate: Long? = null,
    val endDate: Long? = null,
    val levels: Set<LogLevel> = DEFAULT_LEVELS,
    val labels: Set<String> = emptySet(),
    val hiddenLabels: Set<String> = emptySet(),
    val disabledSections: Set<FilterSection> = emptySet(),
) {
    companion object {
        val DEFAULT_LEVELS = LogLevel.entries.toSet() - LogLevel.TRACE
    }

    val isModified: Boolean
        get() = FilterSection.entries.any { !isDefault(it) }

    fun isDefault(section: FilterSection): Boolean {
        val defaults = ConsoleFilters()
        return when (section) {
            FilterSection.RESPONSE -> statusMin.isEmpty() && statusMax.isEmpty() && durationMin.isEmpty() && durationMax.isEmpty() &&
                responseSizeMin.isEmpty() && responseSizeMax.isEmpty() && contentType == defaults.contentType
            FilterSection.REQUEST -> method == null && requestSizeMin.isEmpty() && requestSizeMax.isEmpty()
            FilterSection.CUSTOM -> customFilters.isEmpty()
            FilterSection.HOSTS -> hosts.isEmpty()
            FilterSection.ADVANCED -> taskType == null && streamProtocol == null && state == null &&
                source == SourceFilter.ANY && !isRedirectOnly
            FilterSection.TIME -> startDate == null && endDate == null
            FilterSection.LEVELS -> levels == DEFAULT_LEVELS
            FilterSection.LABELS -> labels.isEmpty() && hiddenLabels.isEmpty()
        }
    }

    fun reset(section: FilterSection): ConsoleFilters {
        val defaults = ConsoleFilters()
        val cleared = copy(disabledSections = disabledSections - section)
        return when (section) {
            FilterSection.RESPONSE -> cleared.copy(
                statusMin = "",
                statusMax = "",
                durationMin = "",
                durationMax = "",
                durationUnit = defaults.durationUnit,
                responseSizeMin = "",
                responseSizeMax = "",
                responseSizeUnit = defaults.responseSizeUnit,
                contentType = defaults.contentType,
            )
            FilterSection.REQUEST -> cleared.copy(
                method = null,
                requestSizeMin = "",
                requestSizeMax = "",
                requestSizeUnit = defaults.requestSizeUnit,
            )
            FilterSection.CUSTOM -> cleared.copy(customFilters = emptyList(), isAnyCustomFilter = false)
            FilterSection.HOSTS -> cleared.copy(hosts = emptySet())
            FilterSection.ADVANCED -> cleared.copy(
                taskType = null,
                streamProtocol = null,
                state = null,
                source = SourceFilter.ANY,
                isRedirectOnly = false,
            )
            FilterSection.TIME -> cleared.copy(startDate = null, endDate = null)
            FilterSection.LEVELS -> cleared.copy(levels = DEFAULT_LEVELS)
            FilterSection.LABELS -> cleared.copy(labels = emptySet(), hiddenLabels = emptySet())
        }
    }
}
