package org.abolestan.pulsios.ui.console

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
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
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.query.ConsoleMode
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_close
import org.abolestan.pulsios.resources.inspector_console
import org.abolestan.pulsios.resources.inspector_done
import org.abolestan.pulsios.resources.inspector_filters
import org.abolestan.pulsios.resources.inspector_group_by
import org.abolestan.pulsios.resources.inspector_items_count
import org.abolestan.pulsios.resources.inspector_logs
import org.abolestan.pulsios.resources.inspector_logs_count
import org.abolestan.pulsios.resources.inspector_many_selected
import org.abolestan.pulsios.resources.inspector_more
import org.abolestan.pulsios.resources.inspector_network
import org.abolestan.pulsios.resources.inspector_one_selected
import org.abolestan.pulsios.resources.inspector_remove_logs
import org.abolestan.pulsios.resources.inspector_select
import org.abolestan.pulsios.resources.inspector_select_items
import org.abolestan.pulsios.resources.inspector_sessions
import org.abolestan.pulsios.resources.inspector_settings
import org.abolestan.pulsios.resources.inspector_share
import org.abolestan.pulsios.resources.inspector_sort_by
import org.abolestan.pulsios.resources.inspector_tasks_count
import org.abolestan.pulsios.resources.svg_ic_pulsios_mark_small
import org.jetbrains.compose.resources.painterResource
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.ui.component.GlassButton
import org.abolestan.pulsios.ui.component.GlassGroup
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.SheetTextButton
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorSheet
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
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
    val selected = controller.selection.size
    val title = when {
        !controller.isSelecting -> stringResource(
            when (mode) {
                ConsoleMode.ALL -> Res.string.inspector_console
                ConsoleMode.LOGS -> Res.string.inspector_logs
                ConsoleMode.NETWORK -> Res.string.inspector_network
            },
        )
        selected == 0 -> stringResource(Res.string.inspector_select_items)
        selected == 1 -> stringResource(Res.string.inspector_one_selected)
        else -> stringResource(Res.string.inspector_many_selected, selected)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painter = painterResource(Res.drawable.svg_ic_pulsios_mark_small),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Label(
                text = title,
                style = textStyle(
                    size = if (controller.isSelecting) 20 else 24,
                    color = colors.primary,
                    weight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (!controller.isSelecting) {
                Label(
                    text = subtitle,
                    style = textStyle(size = 12, color = colors.secondary),
                    maxLines = 1,
                )
            }
        }
        if (controller.isSelecting) {
            SheetTextButton(
                text = stringResource(Res.string.inspector_done),
                onClick = controller::selectionDoneClicked,
            )
        } else {
            GlassGroup {
                GlassButton(
                    icon = InspectorIcons.share,
                    description = stringResource(Res.string.inspector_share),
                    onClick = { controller.sheet = InspectorSheet.SHARE },
                )
                Box {
                    GlassButton(
                        icon = InspectorIcons.more,
                        description = stringResource(Res.string.inspector_more),
                        onClick = { isMoreOpen = true },
                    )
                    if (isMoreOpen) PopupMenu(moreEntries(controller, sectionIds)) { isMoreOpen = false }
                }
                if (onClose != null) {
                    GlassButton(
                        icon = InspectorIcons.close,
                        description = stringResource(Res.string.inspector_close),
                        iconSize = 16.dp,
                        onClick = onClose,
                    )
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
