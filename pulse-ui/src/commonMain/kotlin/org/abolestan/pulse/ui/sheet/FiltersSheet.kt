package org.abolestan.pulse.ui.sheet

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.time.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import org.abolestan.pulse.format.localDateTime
import org.abolestan.pulse.model.LogLevel
import org.abolestan.pulse.model.stream.StreamProtocol
import org.abolestan.pulse.model.TaskState
import org.abolestan.pulse.model.TaskType
import org.abolestan.pulse.query.ConsoleMode
import org.abolestan.pulse.query.filter.FilterSection
import org.abolestan.pulse.query.filter.SourceFilter
import org.abolestan.pulse.resources.*
import org.abolestan.pulse.store.InspectorSnapshot
import org.abolestan.pulse.ui.component.BottomSheet
import org.abolestan.pulse.ui.component.Card
import org.abolestan.pulse.ui.component.DashedPill
import org.abolestan.pulse.ui.component.FormRow
import org.abolestan.pulse.ui.component.Label
import org.abolestan.pulse.ui.component.SheetConfirmButton
import org.abolestan.pulse.ui.component.SheetTextButton
import org.abolestan.pulse.ui.component.Switch
import org.abolestan.pulse.ui.console.levelColor
import org.abolestan.pulse.ui.details.CardSeparator
import org.abolestan.pulse.ui.state.InspectorController
import org.abolestan.pulse.ui.state.InspectorSheet
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

internal const val COLLAPSED_HOSTS = 3

private const val HALF_HOUR = 1_800_000L

private const val HOUR = 3_600_000L

internal val httpMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS")

@Composable
fun FiltersSheet(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
) {
    val filters = controller.filters
    val mode = controller.settings.mode
    BottomSheet(
        title = stringResource(Res.string.inspector_filters),
        onDismiss = controller::sheetDismissed,
        leading = {
            SheetTextButton(
                text = stringResource(Res.string.inspector_recents),
                onClick = { controller.sheet = InspectorSheet.RECENT_FILTERS },
                isEnabled = controller.settings.recentFilters.isNotEmpty(),
            )
        },
        trailing = {
            SheetConfirmButton(stringResource(Res.string.inspector_done), controller::sheetDismissed)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (filters.isModified) {
                ResetAll(controller)
            }
            if (mode != ConsoleMode.LOGS) {
                ResponseSection(controller)
                RequestSection(controller)
            }
            CustomSection(controller)
            if (mode != ConsoleMode.LOGS) {
                HostsSection(controller, snapshot)
                AdvancedSection(controller)
            }
            if (mode != ConsoleMode.NETWORK) {
                LevelsSection(controller)
                LabelsSection(controller, snapshot)
            }
            TimeSection(controller)
            Spacer(Modifier.height(32.dp))
            ResetAll(controller)
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ResetAll(controller: InspectorController) {
    val colors = LocalInspectorColors.current
    val isEnabled = controller.filters.isModified
    Card {
        FormRow(onClick = if (isEnabled) controller::filtersResetClicked else null) {
            Label(
                text = stringResource(Res.string.inspector_reset_all),
                style = textStyle(size = 17, color = if (isEnabled) colors.red else colors.tertiary)
                    .copy(textAlign = TextAlign.Center),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun AdvancedSection(controller: InspectorController) {
    val filters = controller.filters
    val any = stringResource(Res.string.inspector_any)
    FilterHeader(controller, FilterSection.ADVANCED, Res.string.inspector_advanced)
    Card {
        val taskTypes = mapOf(
            TaskType.DATA to stringResource(Res.string.inspector_task_data),
            TaskType.DOWNLOAD to stringResource(Res.string.inspector_task_download),
            TaskType.UPLOAD to stringResource(Res.string.inspector_task_upload),
            TaskType.STREAM to stringResource(Res.string.inspector_task_stream),
            TaskType.WEB_SOCKET to stringResource(Res.string.inspector_task_web_socket),
        )
        PickerRow(
            title = Res.string.inspector_task_type,
            selected = filters.taskType,
            options = listOf<TaskType?>(null) + TaskType.entries,
            optionTitle = { taskTypes[it] ?: any },
        ) { controller.filters = filters.copy(taskType = it) }
        CardSeparator()
        PickerRow(
            title = Res.string.inspector_stream_protocol,
            selected = filters.streamProtocol,
            options = listOf<StreamProtocol?>(null) + StreamProtocol.entries,
            optionTitle = { it?.title ?: any },
        ) { controller.filters = filters.copy(streamProtocol = it) }
        CardSeparator()
        val states = mapOf(
            TaskState.PENDING to stringResource(Res.string.inspector_status_pending),
            TaskState.SUCCESS to stringResource(Res.string.inspector_status_success),
            TaskState.FAILURE to stringResource(Res.string.inspector_status_failure),
        )
        PickerRow(
            title = Res.string.inspector_request_state,
            selected = filters.state,
            options = listOf<TaskState?>(null) + TaskState.entries,
            optionTitle = { states[it] ?: any },
        ) { controller.filters = filters.copy(state = it) }
        CardSeparator()
        val sources = mapOf(
            SourceFilter.ANY to any,
            SourceFilter.NETWORK to stringResource(Res.string.inspector_source_network),
            SourceFilter.CACHE to stringResource(Res.string.inspector_source_cache),
        )
        PickerRow(
            title = Res.string.inspector_response_source,
            selected = filters.source,
            options = SourceFilter.entries,
            optionTitle = { sources.getValue(it) },
        ) { controller.filters = filters.copy(source = it) }
        CardSeparator()
        FormRow {
            Label(
                text = stringResource(Res.string.inspector_redirect),
                style = textStyle(size = 17, color = LocalInspectorColors.current.primary),
                modifier = Modifier.weight(1f),
            )
            Switch(filters.isRedirectOnly) { controller.filters = filters.copy(isRedirectOnly = it) }
        }
    }
}

@Composable
private fun LevelsSection(controller: InspectorController) {
    val colors = LocalInspectorColors.current
    val filters = controller.filters
    FilterHeader(controller, FilterSection.LEVELS, Res.string.inspector_levels)
    Card {
        LogLevel.entries.forEach { level ->
            val isChecked = level in filters.levels
            CheckRow(
                title = level.name.lowercase().replaceFirstChar { it.uppercase() },
                isChecked = isChecked,
                dot = levelColor(level, colors),
                onClick = {
                    controller.filters = filters.copy(
                        levels = if (isChecked) filters.levels - level else filters.levels + level,
                    )
                },
            )
        }
        val isAll = filters.levels.size == LogLevel.entries.size
        FormRow(
            onClick = {
                controller.filters = filters.copy(levels = if (isAll) emptySet() else LogLevel.entries.toSet())
            },
        ) {
            Label(
                text = stringResource(
                    if (isAll) Res.string.inspector_deselect_all else Res.string.inspector_select_all,
                ),
                style = textStyle(size = 17, color = colors.blue),
            )
        }
    }
}

@Composable
private fun LabelsSection(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
) {
    val filters = controller.filters
    val labels = remember(snapshot.messages) { snapshot.messages.map { it.label }.distinct().sorted() }
    if (labels.isEmpty()) return
    FilterHeader(controller, FilterSection.LABELS, Res.string.inspector_labels)
    Card {
        labels.forEach { label ->
            val isChecked = label !in filters.hiddenLabels && (filters.labels.isEmpty() || label in filters.labels)
            CheckRow(
                title = label,
                isChecked = isChecked,
                onClick = {
                    val shown = if (filters.labels.isEmpty()) labels.toSet() else filters.labels - ""
                    val current = shown - filters.hiddenLabels
                    val next = if (isChecked) current - label else current + label
                    controller.filters = filters.copy(
                        labels = when {
                            next.size == labels.size -> emptySet()
                            next.isEmpty() -> setOf("")
                            else -> next
                        },
                        hiddenLabels = emptySet(),
                    )
                },
            )
        }
    }
}

@Composable
private fun TimeSection(controller: InspectorController) {
    val filters = controller.filters
    fun range(
        start: Long?,
        end: Long?,
    ) {
        controller.filters = controller.filters.copy(startDate = start, endDate = end)
    }
    FilterHeader(controller, FilterSection.TIME, Res.string.inspector_time_period)
    Card {
        DateRow(Res.string.inspector_start_date, Res.string.inspector_set_start_date, filters.startDate) {
            range(it, controller.filters.endDate)
        }
        CardSeparator()
        DateRow(Res.string.inspector_end_date, Res.string.inspector_set_end_date, filters.endDate) {
            range(controller.filters.startDate, it)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val now = { Clock.System.now().toEpochMilliseconds() }
            DashedPill(stringResource(Res.string.inspector_period_30_minutes), { range(now() - HALF_HOUR, null) })
            DashedPill(stringResource(Res.string.inspector_period_hour), { range(now() - HOUR, null) })
            DashedPill(
                text = stringResource(Res.string.inspector_period_today),
                onClick = { range(startOfDay(localDateTime(now()).date), null) },
            )
            DashedPill(
                text = stringResource(Res.string.inspector_period_yesterday),
                onClick = {
                    val today = localDateTime(now()).date
                    range(startOfDay(today.minus(1, DateTimeUnit.DAY)), startOfDay(today) - 1)
                },
            )
        }
    }
}
