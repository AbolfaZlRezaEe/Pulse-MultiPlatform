package org.abolestan.pulsios.ui.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.format.formatDateTime
import org.abolestan.pulsios.query.ConsoleFilters
import org.abolestan.pulsios.query.filter.ContentTypeFilter
import org.abolestan.pulsios.query.filter.FilterSection
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.BottomSheet
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.Placeholder
import org.abolestan.pulsios.ui.component.SheetTextButton
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.details.CardSeparator
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorSheet
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

private const val SUMMARY_PARTS = 3

@Composable
private fun summaryParts(filters: ConsoleFilters): List<String> = buildList {
    if (filters.statusMin.isNotEmpty() || filters.statusMax.isNotEmpty()) {
        add("${filters.statusMin}–${filters.statusMax}")
    }
    if (filters.durationMin.isNotEmpty() || filters.durationMax.isNotEmpty()) {
        add("${filters.durationMin}–${filters.durationMax} ${stringResource(filters.durationUnit.title)}")
    }
    if (filters.contentType != ContentTypeFilter.ANY) add(stringResource(filters.contentType.title))
    filters.method?.let { add(it) }
    filters.customFilters.forEach { add(it.value) }
    addAll(filters.hosts.filter { it.isNotEmpty() })
    filters.taskType?.let { add(it.name) }
    filters.state?.let { add(it.name) }
    addAll(filters.labels)
    addAll(filters.hiddenLabels)
    if (isEmpty()) addAll(FilterSection.entries.filter { !filters.isDefault(it) }.map { it.name })
}

@Composable
internal fun RecentFiltersSheet(controller: InspectorController) {
    val colors = LocalInspectorColors.current
    val recent = controller.settings.recentFilters
    BottomSheet(
        title = stringResource(Res.string.inspector_recent_filters),
        onDismiss = { controller.sheet = InspectorSheet.FILTERS },
        leading = {
            SheetTextButton(
                text = stringResource(Res.string.inspector_close),
                onClick = { controller.sheet = InspectorSheet.FILTERS },
            )
        },
        trailing = {
            SheetTextButton(
                text = stringResource(Res.string.inspector_clear_all),
                onClick = { controller.updateSettings { it.copy(recentFilters = emptyList()) } },
                isEnabled = recent.isNotEmpty(),
            )
        },
    ) {
        if (recent.isEmpty()) {
            Placeholder(
                icon = InspectorIcons.clock,
                title = stringResource(Res.string.inspector_no_recent_filters),
                subtitle = stringResource(Res.string.inspector_no_recent_filters_hint),
            )
        }
        LazyColumn {
            items(recent.size) { index ->
                val item = recent[index]
                val parts = summaryParts(item.filters)
                val extra = if (parts.size > SUMMARY_PARTS) " +${parts.size - SUMMARY_PARTS}" else ""
                Card {
                    FormRow(
                        onClick = {
                            controller.filters = item.filters
                            controller.sheet = InspectorSheet.FILTERS
                        },
                    ) {
                        Symbol(InspectorIcons.clock, colors.secondary, 20.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Label(
                                text = parts.take(SUMMARY_PARTS).joinToString(" · ") + extra,
                                style = textStyle(size = 17, color = colors.primary),
                                maxLines = 1,
                            )
                            Label(
                                text = stringResource(
                                    Res.string.inspector_filters_count,
                                    parts.size,
                                    formatDateTime(item.createdAt),
                                ),
                                style = textStyle(size = 13, color = colors.secondary),
                            )
                        }
                        Box(
                            modifier = Modifier.clickable {
                                controller.updateSettings {
                                    it.copy(recentFilters = it.recentFilters - item)
                                }
                            },
                        ) {
                            Symbol(
                                icon = InspectorIcons.trash,
                                tint = colors.red,
                                size = 18.dp,
                                description = stringResource(Res.string.inspector_delete),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun RecentSearchesSheet(controller: InspectorController) {
    val colors = LocalInspectorColors.current
    val recent = controller.settings.recentSearches
    BottomSheet(
        title = stringResource(Res.string.inspector_recent_searches),
        onDismiss = controller::sheetDismissed,
        leading = {
            SheetTextButton(
                text = stringResource(Res.string.inspector_clear_all),
                onClick = { controller.updateSettings { it.copy(recentSearches = emptyList()) } },
                isEnabled = recent.isNotEmpty(),
            )
        },
        trailing = {
            SheetTextButton(stringResource(Res.string.inspector_done), controller::sheetDismissed)
        },
    ) {
        if (recent.isEmpty()) {
            Placeholder(
                icon = InspectorIcons.search,
                title = stringResource(Res.string.inspector_no_recent_searches),
                subtitle = stringResource(Res.string.inspector_no_recent_searches_hint),
            )
        }
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(recent.size) { index ->
                val search = recent[index]
                Card {
                    FormRow(
                        onClick = {
                            controller.updateSettings { it.copy(searchOptions = search.options) }
                            controller.searchTerm = search.term
                            controller.isSearching = true
                            controller.sheetDismissed()
                        },
                    ) {
                        Symbol(InspectorIcons.search, colors.secondary, 18.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Label(search.term, textStyle(size = 17, color = colors.primary))
                            Label(
                                text = "${kindTitle(search.options.kind)} · ${ruleTitle(search.options.rule)}",
                                style = textStyle(size = 12, color = colors.secondary),
                            )
                        }
                        Box(
                            modifier = Modifier.clickable {
                                controller.updateSettings { it.copy(recentSearches = it.recentSearches - search) }
                            },
                        ) {
                            Symbol(
                                icon = InspectorIcons.trash,
                                tint = colors.red,
                                size = 18.dp,
                                description = stringResource(Res.string.inspector_delete),
                            )
                        }
                    }
                    CardSeparator()
                }
            }
        }
    }
}
