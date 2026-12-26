package org.abolestan.pulse.ui.console

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulse.model.InspectorEntry
import org.abolestan.pulse.query.ConsoleMode
import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_close
import org.abolestan.pulse.resources.inspector_console
import org.abolestan.pulse.resources.inspector_done
import org.abolestan.pulse.resources.inspector_filters
import org.abolestan.pulse.resources.inspector_group_by
import org.abolestan.pulse.resources.inspector_items_count
import org.abolestan.pulse.resources.inspector_logs
import org.abolestan.pulse.resources.inspector_logs_count
import org.abolestan.pulse.resources.inspector_many_selected
import org.abolestan.pulse.resources.inspector_more
import org.abolestan.pulse.resources.inspector_network
import org.abolestan.pulse.resources.inspector_one_selected
import org.abolestan.pulse.resources.inspector_remove_logs
import org.abolestan.pulse.resources.inspector_select
import org.abolestan.pulse.resources.inspector_select_items
import org.abolestan.pulse.resources.inspector_sessions
import org.abolestan.pulse.resources.inspector_settings
import org.abolestan.pulse.resources.inspector_share
import org.abolestan.pulse.resources.inspector_sort_by
import org.abolestan.pulse.resources.inspector_tasks_count
import org.abolestan.pulse.store.InspectorSnapshot
import org.abolestan.pulse.ui.component.GlassButton
import org.abolestan.pulse.ui.component.GlassGroup
import org.abolestan.pulse.ui.component.Label
import org.abolestan.pulse.ui.component.MenuEntry
import org.abolestan.pulse.ui.component.PopupMenu
import org.abolestan.pulse.ui.component.SheetTextButton
import org.abolestan.pulse.ui.component.Symbol
import org.abolestan.pulse.ui.state.InspectorController
import org.abolestan.pulse.ui.state.InspectorSheet
import org.abolestan.pulse.ui.theme.InspectorIcons
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ConsoleNavigationBar(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
    entries: List<InspectorEntry>,
    sectionIds: List<String>,
    resultCount: Int?,
    onClose: (() -> Unit)?,
) {
    val colors = LocalInspectorColors.current
    var isModeOpen by remember { mutableStateOf(false) }
    var isMoreOpen by remember { mutableStateOf(false) }
    val mode = controller.settings.mode
    val count = if (resultCount == null) "${entries.size}" else "$resultCount / ${entries.size}"
    val subtitle = stringResource(
        when (mode) {
            ConsoleMode.ALL -> Res.string.inspector_items_count
            ConsoleMode.LOGS -> Res.string.inspector_logs_count
            ConsoleMode.NETWORK -> Res.string.inspector_tasks_count
        },
        count,
    )
    val modes = listOf(
        ConsoleMode.ALL to Res.string.inspector_console,
        ConsoleMode.LOGS to Res.string.inspector_logs,
        ConsoleMode.NETWORK to Res.string.inspector_network,
    ).map { it.first to stringResource(it.second) }
    val selected = controller.selection.size
    val title = when {
        !controller.isSelecting -> modes.first { it.first == mode }.second
        selected == 0 -> stringResource(Res.string.inspector_select_items)
        selected == 1 -> stringResource(Res.string.inspector_one_selected)
        else -> stringResource(Res.string.inspector_many_selected, selected)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 16.dp),
    ) {
        if (onClose != null) {
            GlassGroup(modifier = Modifier.align(Alignment.CenterStart)) {
                GlassButton(
                    icon = InspectorIcons.close,
                    description = stringResource(Res.string.inspector_close),
                    iconSize = 18.dp,
                    onClick = onClose,
                )
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .clickable(enabled = !controller.isSelecting) { isModeOpen = true },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Label(
                    text = title,
                    style = textStyle(
                        size = 17,
                        color = colors.primary,
                        weight = FontWeight.SemiBold,
                    ),
                )
                if (!controller.isSelecting) Symbol(InspectorIcons.chevronDownCircle, colors.gray3, 16.dp)
            }
            if (!controller.isSelecting) {
                Label(
                    text = subtitle,
                    style = textStyle(size = 12, color = colors.secondary),
                )
            }
            if (isModeOpen) {
                val entriesForMode = modes.map { (value, name) ->
                    MenuEntry.Action(
                        title = name,
                        isChecked = value == mode,
                        onClick = { controller.modeSelected(value) },
                    )
                }
                PopupMenu(entriesForMode) { isModeOpen = false }
            }
        }
        Box(modifier = Modifier.align(Alignment.CenterEnd)) {
            if (controller.isSelecting) {
                SheetTextButton(
                    text = stringResource(Res.string.inspector_done),
                    onClick = controller::selectionDoneClicked,
                )
            } else {
                GlassGroup {
                    Box {
                        GlassButton(
                            icon = InspectorIcons.share,
                            description = stringResource(Res.string.inspector_share),
                            iconSize = 22.dp,
                            onClick = { controller.sheet = InspectorSheet.SHARE },
                        )
                    }
                    Box {
                        GlassButton(
                            icon = InspectorIcons.more,
                            description = stringResource(Res.string.inspector_more),
                            iconSize = 22.dp,
                            onClick = { isMoreOpen = true },
                        )
                        if (isMoreOpen) PopupMenu(moreEntries(controller, sectionIds)) { isMoreOpen = false }
                    }
                }
            }
        }
    }
}

@Composable
private fun moreEntries(
    controller: InspectorController,
    sectionIds: List<String>,
): List<MenuEntry> = listOf(
    MenuEntry.Action(
        title = stringResource(Res.string.inspector_select),
        icon = InspectorIcons.select,
        onClick = { controller.isSelecting = true },
    ),
    MenuEntry.Divider,
    MenuEntry.Action(
        title = stringResource(Res.string.inspector_filters),
        icon = InspectorIcons.filtersCircle,
        onClick = { controller.sheet = InspectorSheet.FILTERS },
    ),
    MenuEntry.Action(
        title = stringResource(Res.string.inspector_sessions),
        icon = InspectorIcons.sessions,
        onClick = { controller.sheet = InspectorSheet.SESSIONS },
    ),
    MenuEntry.Divider,
    MenuEntry.Submenu(
        title = stringResource(Res.string.inspector_sort_by),
        icon = InspectorIcons.sortArrows,
        entries = sortEntries(controller),
    ),
    MenuEntry.Submenu(
        title = stringResource(Res.string.inspector_group_by),
        icon = InspectorIcons.group,
        entries = groupEntries(controller, sectionIds),
    ),
    MenuEntry.Divider,
    MenuEntry.Action(
        title = stringResource(Res.string.inspector_settings),
        icon = InspectorIcons.gear,
        onClick = { controller.sheet = InspectorSheet.SETTINGS },
    ),
    MenuEntry.Action(
        title = stringResource(Res.string.inspector_remove_logs),
        icon = InspectorIcons.trash,
        isDestructive = true,
        onClick = { controller.store.removeAll() },
    ),
)
