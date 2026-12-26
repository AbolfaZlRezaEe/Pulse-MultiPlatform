package org.abolestan.pulsios.ui.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.query.ConsoleFilters
import org.abolestan.pulsios.query.filter.ContentTypeFilter
import org.abolestan.pulsios.query.filter.CustomFilter
import org.abolestan.pulsios.query.filter.DurationUnit
import org.abolestan.pulsios.query.filter.FilterSection
import org.abolestan.pulsios.query.filter.SizeUnit
import org.abolestan.pulsios.query.filter.StatusFilter
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.DashedPill
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.component.Picker
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.Segmented
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.details.CardSeparator
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

private const val COLLAPSED_HOSTS = 3

private val httpMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS")

@Composable
internal fun ResponseSection(controller: InspectorController) {
    val filters = controller.filters
    fun update(value: ConsoleFilters) {
        controller.filters = value
    }
    FilterHeader(controller, FilterSection.RESPONSE, Res.string.inspector_response)
    Card {
        RangeRow(
            title = Res.string.inspector_status_code,
            minimum = filters.statusMin,
            maximum = filters.statusMax,
            onChange = { min, max -> update(filters.copy(statusMin = min, statusMax = max)) },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusFilter.entries.forEach { status ->
                val title = stringResource(
                    when (status) {
                        StatusFilter.SUCCESS -> Res.string.inspector_status_2xx
                        StatusFilter.REDIRECTS -> Res.string.inspector_status_3xx
                        StatusFilter.CLIENT_ERRORS -> Res.string.inspector_status_4xx
                        StatusFilter.SERVER_ERRORS -> Res.string.inspector_status_5xx
                        StatusFilter.ALL_ERRORS -> Res.string.inspector_status_errors
                    },
                )
                DashedPill(
                    text = title,
                    onClick = {
                        update(
                            filters.copy(
                                statusMin = status.range.first.toString(),
                                statusMax = status.range.last.toString(),
                            ),
                        )
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        CardSeparator()
        RangeRow(
            title = Res.string.inspector_duration,
            minimum = filters.durationMin,
            maximum = filters.durationMax,
            onChange = { min, max -> update(filters.copy(durationMin = min, durationMax = max)) },
        ) {
            Picker(filters.durationUnit, DurationUnit.entries, { stringResource(it.title) }) {
                update(filters.copy(durationUnit = it))
            }
        }
        CardSeparator()
        RangeRow(
            title = Res.string.inspector_body_size,
            minimum = filters.responseSizeMin,
            maximum = filters.responseSizeMax,
            onChange = { min, max -> update(filters.copy(responseSizeMin = min, responseSizeMax = max)) },
        ) {
            Picker(filters.responseSizeUnit, SizeUnit.entries, { stringResource(it.title) }) {
                update(filters.copy(responseSizeUnit = it))
            }
        }
        CardSeparator()
        PickerRow(
            title = Res.string.inspector_content_type,
            selected = filters.contentType,
            options = ContentTypeFilter.entries,
            optionTitle = { stringResource(it.title) },
        ) { update(filters.copy(contentType = it)) }
    }
}

@Composable
internal fun RequestSection(controller: InspectorController) {
    val filters = controller.filters
    FilterHeader(controller, FilterSection.REQUEST, Res.string.inspector_request)
    Card {
        val any = stringResource(Res.string.inspector_any)
        PickerRow(
            title = Res.string.inspector_http_method,
            selected = filters.method,
            options = listOf<String?>(null) + httpMethods,
            optionTitle = { it ?: any },
        ) { controller.filters = filters.copy(method = it) }
        CardSeparator()
        RangeRow(
            title = Res.string.inspector_body_size,
            minimum = filters.requestSizeMin,
            maximum = filters.requestSizeMax,
            onChange = { min, max ->
                controller.filters = filters.copy(requestSizeMin = min, requestSizeMax = max)
            },
        ) {
            Picker(filters.requestSizeUnit, SizeUnit.entries, { stringResource(it.title) }) {
                controller.filters = filters.copy(requestSizeUnit = it)
            }
        }
    }
}

@Composable
internal fun CustomSection(controller: InspectorController) {
    val colors = LocalInspectorColors.current
    val filters = controller.filters
    FilterHeader(controller, FilterSection.CUSTOM, Res.string.inspector_filters)
    Card {
        if (filters.customFilters.size >= 2) {
            Segmented(
                options = listOf(
                    stringResource(Res.string.inspector_and),
                    stringResource(Res.string.inspector_or),
                ),
                selected = if (filters.isAnyCustomFilter) 1 else 0,
                onSelect = { controller.filters = filters.copy(isAnyCustomFilter = it == 1) },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp),
            )
        }
        filters.customFilters.forEach { CustomFilterRow(controller, it) }
        FormRow(onClick = { controller.editedFilter = CustomFilter(id = controller.store.newId()) }) {
            Label(
                text = stringResource(Res.string.inspector_add_filter),
                style = textStyle(size = 17, color = colors.accent),
            )
        }
    }
}

@Composable
private fun CustomFilterRow(
    controller: InspectorController,
    filter: CustomFilter,
) {
    val colors = LocalInspectorColors.current
    var isMenuOpen by remember { mutableStateOf(false) }
    fun change(transform: (List<CustomFilter>) -> List<CustomFilter>) {
        controller.filters = controller.filters.copy(customFilters = transform(controller.filters.customFilters))
    }

    val entries = listOf(
        MenuEntry.Action(stringResource(Res.string.inspector_edit)) { controller.editedFilter = filter },
        MenuEntry.Action(
            stringResource(
                if (filter.isEnabled) Res.string.inspector_disable else Res.string.inspector_enable,
            ),
        ) { change { list -> list.map { if (it.id == filter.id) it.copy(isEnabled = !it.isEnabled) else it } } },
        MenuEntry.Action(stringResource(Res.string.inspector_duplicate)) {
            change { it + filter.copy(id = controller.store.newId()) }
        },
        MenuEntry.Action(stringResource(Res.string.inspector_delete), isDestructive = true) {
            change { list -> list.filter { it.id != filter.id } }
        },
    )
    FormRow(onClick = { isMenuOpen = true }) {
        val tint = if (filter.isEnabled) colors.primary else colors.tertiary
        val rule = ruleTitle(filter.options.rule)
        val field = fieldTitle(filter.field)
        Label(
            text = "$field ${if (filter.isInverted) "≠" else ""} $rule \"${filter.value}\"",
            style = textStyle(size = 17, color = tint),
            modifier = Modifier.weight(1f),
            maxLines = 2,
        )
        val remove = stringResource(Res.string.inspector_remove)
        Box(modifier = Modifier.clickable { change { list -> list.filter { it.id != filter.id } } }) {
            Symbol(
                icon = InspectorIcons.close,
                tint = colors.secondary,
                size = 14.dp,
                description = remove,
            )
        }
        if (isMenuOpen) PopupMenu(entries) { isMenuOpen = false }
    }
    CardSeparator()
}

@Composable
internal fun HostsSection(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
) {
    val colors = LocalInspectorColors.current
    val filters = controller.filters
    val hosts = remember(snapshot.tasks) {
        snapshot.tasks.map { UrlParts(it.url).host }.filter { it.isNotEmpty() }.distinct().sorted()
    }
    var isExpanded by remember { mutableStateOf(false) }
    if (hosts.isEmpty()) return
    FilterHeader(controller, FilterSection.HOSTS, Res.string.inspector_hosts)
    Card {
        val shown = if (isExpanded) hosts else hosts.take(COLLAPSED_HOSTS)
        if (isExpanded) {
            FormRow {
                Label(
                    text = stringResource(Res.string.inspector_select_all),
                    style = textStyle(size = 17, color = colors.accent),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { controller.filters = filters.copy(hosts = emptySet()) },
                )
                Label(
                    text = stringResource(Res.string.inspector_deselect_all),
                    style = textStyle(size = 17, color = colors.accent),
                    modifier = Modifier.clickable { controller.filters = filters.copy(hosts = setOf("")) },
                )
            }
        }
        shown.forEach { host ->
            val isChecked = filters.hosts.isEmpty() || host in filters.hosts
            CheckRow(
                title = host,
                isChecked = isChecked,
                onClick = {
                    val current = if (filters.hosts.isEmpty()) hosts.toSet() else filters.hosts - ""
                    val next = if (isChecked) current - host else current + host
                    controller.filters = filters.copy(
                        hosts = when {
                            next.size == hosts.size -> emptySet()
                            next.isEmpty() -> setOf("")
                            else -> next
                        },
                    )
                },
            )
        }
        if (hosts.size > COLLAPSED_HOSTS && !isExpanded) {
            FormRow(onClick = { isExpanded = true }) {
                Label(
                    text = stringResource(Res.string.inspector_view_all, hosts.size),
                    style = textStyle(size = 17, color = colors.accent),
                )
            }
        }
    }
}
