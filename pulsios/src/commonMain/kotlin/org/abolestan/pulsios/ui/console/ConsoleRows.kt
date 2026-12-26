package org.abolestan.pulsios.ui.console

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.abolestan.pulsios.export.ShareFormat
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.query.EntrySection
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_apply
import org.abolestan.pulsios.resources.inspector_no_more_results
import org.abolestan.pulsios.resources.inspector_no_results
import org.abolestan.pulsios.resources.inspector_no_results_hint
import org.abolestan.pulsios.resources.inspector_other_sessions
import org.abolestan.pulsios.search.SearchRow
import org.abolestan.pulsios.ui.component.Checkbox
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.Placeholder
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.motion.controlSpec
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.LocalInspectorScope
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SectionHeader(
    controller: InspectorController,
    section: EntrySection,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInspectorColors.current
    val isCollapsed = section.id in controller.collapsedSections
    val rotation by animateFloatAsState(if (isCollapsed) -90f else 0f, controlSpec())
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                controller.collapsedSections = if (isCollapsed) {
                    controller.collapsedSections - section.id
                } else {
                    controller.collapsedSections + section.id
                }
            }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Label(
            text = section.titleResource?.let { stringResource(it) } ?: section.title,
            style = textStyle(
                size = 17,
                color = colors.secondary,
                weight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false),
        )
        Label(
            text = "${section.entries.size}",
            style = textStyle(size = 17, color = colors.tertiary),
        )
        Box(modifier = Modifier.weight(0.01f))
        Symbol(
            icon = InspectorIcons.chevronDown,
            tint = colors.tertiary,
            size = 13.dp,
            modifier = Modifier.graphicsLayer { rotationZ = rotation },
        )
    }
}

@Composable
internal fun EntryRow(
    controller: InspectorController,
    entry: InspectorEntry,
    selectionProgress: State<Float>,
    modifier: Modifier = Modifier,
) {
    val scope = LocalInspectorScope.current
    val isCheckboxShown by remember(selectionProgress) { derivedStateOf { selectionProgress.value > 0f } }
    CellContainer(
        modifier = modifier.cardShape(),
        stripe = entryColor(entry, LocalInspectorColors.current),
        onClick = {
            when {
                controller.isSelecting -> controller.selectionToggled(entry.id)
                entry is InspectorEntry.Task -> controller.open(InspectorRoute.Task(entry.id))
                else -> controller.open(InspectorRoute.Message(entry.id))
            }
        },
        menu = { entryMenu(controller, entry) },
        onSwipeShare = if (controller.isSelecting) {
            null
        } else {
            { scope.launch { controller.share(listOf(entry), ShareFormat.HTML) } }
        },
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCheckboxShown) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer { alpha = selectionProgress.value }
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val width = (placeable.width * selectionProgress.value).roundToInt()
                                layout(width, placeable.height) { placeable.place(width - placeable.width, 0) }
                            }
                            .padding(start = 16.dp),
                    ) { Checkbox(entry.id in controller.selection) }
                }
                Box(modifier = Modifier.weight(1f)) {
                    when (entry) {
                        is InspectorEntry.Task -> TaskCell(entry.task)
                        is InspectorEntry.Message -> MessageCell(entry.message)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SearchResultRow(
    controller: InspectorController,
    row: SearchRow,
) {
    Column {
        when (row) {
            is SearchRow.Entry -> SearchEntryRow(controller, row)
            is SearchRow.Occurrence -> OccurrenceRow(controller, row.taskId, row.occurrence)
        }
        val isLast = when (row) {
            is SearchRow.Entry -> row.isLast
            is SearchRow.Occurrence -> row.isLast
        }
        if (isLast) Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SearchEntryRow(
    controller: InspectorController,
    row: SearchRow.Entry,
) {
    val entry = row.entry
    CellContainer(
        modifier = Modifier.cardShape(),
        stripe = entryColor(entry, LocalInspectorColors.current),
        onClick = {
            controller.rememberSearch()
            controller.open(
                when (entry) {
                    is InspectorEntry.Task -> InspectorRoute.Task(entry.id)
                    is InspectorEntry.Message -> InspectorRoute.Message(entry.id)
                },
            )
        },
        menu = { entryMenu(controller, entry) },
    ) {
        when (entry) {
            is InspectorEntry.Task -> TaskCell(entry.task, row.urlRanges)
            is InspectorEntry.Message -> MessageCell(entry.message)
        }
    }
}

@Composable
internal fun SearchFooter(
    controller: InspectorController,
    isEmpty: Boolean,
    otherCount: Int,
) {
    val colors = LocalInspectorColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        if (isEmpty) {
            Placeholder(
                icon = InspectorIcons.search,
                title = stringResource(Res.string.inspector_no_results, controller.searchTerm),
                subtitle = stringResource(Res.string.inspector_no_results_hint),
            )
        } else {
            Label(
                text = stringResource(Res.string.inspector_no_more_results),
                style = textStyle(size = 13, color = colors.secondary),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(12.dp),
            )
        }
        if (otherCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label(
                    text = stringResource(Res.string.inspector_other_sessions, otherCount),
                    style = textStyle(size = 15, color = colors.secondary),
                    modifier = Modifier.weight(1f),
                )
                Label(
                    text = stringResource(Res.string.inspector_apply),
                    style = textStyle(size = 15, color = colors.accent),
                    modifier = Modifier
                        .clickable { controller.selectedSessions = emptySet() }
                        .padding(8.dp),
                )
            }
        }
    }
}
