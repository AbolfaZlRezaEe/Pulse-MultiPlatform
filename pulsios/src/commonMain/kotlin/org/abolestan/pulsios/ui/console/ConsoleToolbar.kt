package org.abolestan.pulsios.ui.console

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.query.ConsoleMode
import org.abolestan.pulsios.query.GroupKey
import org.abolestan.pulsios.query.SortKey
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_ascending
import org.abolestan.pulsios.resources.inspector_collapse_all
import org.abolestan.pulsios.resources.inspector_descending
import org.abolestan.pulsios.resources.inspector_errors_only
import org.abolestan.pulsios.resources.inspector_expand_all
import org.abolestan.pulsios.resources.inspector_filters
import org.abolestan.pulsios.resources.inspector_group_by
import org.abolestan.pulsios.resources.inspector_group_content_type
import org.abolestan.pulsios.resources.inspector_group_error_code
import org.abolestan.pulsios.resources.inspector_group_file
import org.abolestan.pulsios.resources.inspector_group_host
import org.abolestan.pulsios.resources.inspector_group_label
import org.abolestan.pulsios.resources.inspector_group_level
import org.abolestan.pulsios.resources.inspector_group_method
import org.abolestan.pulsios.resources.inspector_group_session
import org.abolestan.pulsios.resources.inspector_group_state
import org.abolestan.pulsios.resources.inspector_group_status_code
import org.abolestan.pulsios.resources.inspector_group_task_type
import org.abolestan.pulsios.resources.inspector_group_url
import org.abolestan.pulsios.resources.inspector_ordering
import org.abolestan.pulsios.resources.inspector_remove_grouping
import org.abolestan.pulsios.resources.inspector_reset
import org.abolestan.pulsios.resources.inspector_search_options
import org.abolestan.pulsios.resources.inspector_sessions
import org.abolestan.pulsios.resources.inspector_sort_by
import org.abolestan.pulsios.resources.inspector_sort_date
import org.abolestan.pulsios.resources.inspector_sort_duration
import org.abolestan.pulsios.resources.inspector_sort_level
import org.abolestan.pulsios.resources.inspector_sort_request_size
import org.abolestan.pulsios.resources.inspector_sort_response_size
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.motion.controlSpec
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorSheet
import org.abolestan.pulsios.ui.theme.InspectorIcon
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun sortTitle(key: SortKey): String = stringResource(
    when (key) {
        SortKey.DATE -> Res.string.inspector_sort_date
        SortKey.DURATION -> Res.string.inspector_sort_duration
        SortKey.REQUEST_SIZE -> Res.string.inspector_sort_request_size
        SortKey.RESPONSE_SIZE -> Res.string.inspector_sort_response_size
        SortKey.LEVEL -> Res.string.inspector_sort_level
    },
)

@Composable
internal fun groupTitle(key: GroupKey): String = stringResource(
    when (key) {
        GroupKey.URL -> Res.string.inspector_group_url
        GroupKey.HOST -> Res.string.inspector_group_host
        GroupKey.METHOD -> Res.string.inspector_group_method
        GroupKey.TASK_TYPE -> Res.string.inspector_group_task_type
        GroupKey.STATUS_CODE -> Res.string.inspector_group_status_code
        GroupKey.ERROR_CODE -> Res.string.inspector_group_error_code
        GroupKey.STATE -> Res.string.inspector_group_state
        GroupKey.CONTENT_TYPE -> Res.string.inspector_group_content_type
        GroupKey.SESSION -> Res.string.inspector_group_session
        GroupKey.LABEL -> Res.string.inspector_group_label
        GroupKey.LEVEL -> Res.string.inspector_group_level
        GroupKey.FILE -> Res.string.inspector_group_file
    },
)

@Composable
internal fun sortEntries(controller: InspectorController): List<MenuEntry> {
    val keys = if (controller.settings.mode == ConsoleMode.LOGS) {
        listOf(SortKey.DATE, SortKey.LEVEL)
    } else {
        listOf(SortKey.DATE, SortKey.DURATION, SortKey.REQUEST_SIZE, SortKey.RESPONSE_SIZE)
    }
    val sort = keys.map { key ->
        MenuEntry.Action(
            title = sortTitle(key),
            isChecked = controller.settings.sortKey == key,
            onClick = { controller.sortSelected(key) },
        )
    }
    val order = listOf(
        Res.string.inspector_descending to false,
        Res.string.inspector_ascending to true,
    ).map { (title, isAscending) ->
        MenuEntry.Action(
            title = stringResource(title),
            isChecked = controller.settings.isAscending == isAscending,
            onClick = { controller.orderSelected(isAscending) },
        )
    }
    return listOf<MenuEntry>(MenuEntry.Header(stringResource(Res.string.inspector_sort_by))) + sort +
        MenuEntry.Divider + MenuEntry.Header(stringResource(Res.string.inspector_ordering)) + order
}

@Composable
internal fun groupEntries(
    controller: InspectorController,
    sectionIds: List<String>,
): List<MenuEntry> {
    val keys = if (controller.settings.mode == ConsoleMode.LOGS) {
        listOf(GroupKey.LABEL, GroupKey.LEVEL, GroupKey.FILE, GroupKey.SESSION)
    } else {
        listOf(
            GroupKey.URL,
            GroupKey.HOST,
            GroupKey.METHOD,
            GroupKey.TASK_TYPE,
            GroupKey.STATUS_CODE,
            GroupKey.ERROR_CODE,
            GroupKey.STATE,
            GroupKey.CONTENT_TYPE,
            GroupKey.SESSION,
        )
    }
    val entries = mutableListOf<MenuEntry>()
    if (controller.settings.groupKey != null) {
        entries += MenuEntry.Action(
            title = stringResource(Res.string.inspector_collapse_all),
            icon = InspectorIcons.collapse,
            onClick = { controller.collapsedSections = sectionIds.toSet() },
        )
        entries += MenuEntry.Action(
            title = stringResource(Res.string.inspector_expand_all),
            icon = InspectorIcons.expand,
            onClick = { controller.collapsedSections = emptySet() },
        )
        entries += MenuEntry.Action(
            title = stringResource(Res.string.inspector_remove_grouping),
            icon = InspectorIcons.list,
            isDestructive = true,
            onClick = { controller.groupSelected(null) },
        )
        entries += MenuEntry.Divider
    }
    entries += MenuEntry.Header(stringResource(Res.string.inspector_group_by))
    keys.forEach { key ->
        entries += MenuEntry.Action(
            title = groupTitle(key),
            isChecked = controller.settings.groupKey == key,
            onClick = { controller.groupSelected(key) },
        )
    }
    return entries
}

@Composable
private fun Pill(
    onClick: () -> Unit,
    icon: InspectorIcon? = null,
    description: String? = null,
    title: String? = null,
    isActive: Boolean = false,
    activeColor: Color? = null,
    onReset: (() -> Unit)? = null,
) {
    val colors = LocalInspectorColors.current
    val content by animateColorAsState(
        when {
            !isActive -> colors.accent
            activeColor != null -> Color.White
            else -> colors.onAccent
        },
        controlSpec(),
    )
    val background by animateColorAsState(if (isActive) activeColor ?: colors.accent else colors.card, controlSpec())
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .drawBehind { drawRect(background) }
            .clickable(onClick = onClick)
            .animateContentSize(controlSpec())
            .padding(
                start = 10.dp,
                top = 6.dp,
                bottom = 6.dp,
                end = if (onReset != null) 4.dp else 10.dp,
            )
            .height(18.dp)
            .widthIn(min = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        icon?.let {
            Symbol(
                icon = it,
                tint = content,
                size = if (title == null) 16.dp else 12.dp,
                description = description,
            )
        }
        title?.let {
            Label(
                text = it,
                style = textStyle(
                    size = 13,
                    color = content,
                    weight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
        if (onReset != null) {
            val reset = stringResource(Res.string.inspector_reset)
            Box(
                modifier = Modifier
                    .clickable(onClick = onReset)
                    .padding(horizontal = 4.dp),
            ) {
                Symbol(
                    icon = InspectorIcons.xCircleFill,
                    tint = content.copy(alpha = 0.85f),
                    size = 15.dp,
                    description = reset,
                )
            }
        }
    }
}

@Composable
internal fun ConsoleToolbar(
    controller: InspectorController,
    sectionIds: List<String>,
) {
    val colors = LocalInspectorColors.current
    var isSortOpen by remember { mutableStateOf(false) }
    var isGroupOpen by remember { mutableStateOf(false) }
    val isSessionsActive = controller.selectedSessions != setOf(controller.store.currentSessionId)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Pill(
            title = stringResource(Res.string.inspector_filters),
            isActive = controller.filters.isModified,
            onClick = { controller.sheet = InspectorSheet.FILTERS },
            onReset = if (controller.filters.isModified) controller::filtersResetClicked else null,
        )
        Pill(
            title = stringResource(Res.string.inspector_errors_only),
            isActive = controller.isOnlyErrors,
            activeColor = colors.red,
            onClick = { controller.isOnlyErrors = !controller.isOnlyErrors },
        )
        Box {
            val settings = controller.settings
            val isModified = settings.sortKey != SortKey.DATE || settings.isAscending
            Pill(
                icon = if (settings.isAscending) InspectorIcons.arrowUp else InspectorIcons.arrowDown,
                description = stringResource(Res.string.inspector_sort_by),
                title = sortTitle(settings.sortKey),
                isActive = isModified,
                onClick = { isSortOpen = true },
                onReset = if (isModified) {
                    {
                        controller.sortSelected(SortKey.DATE)
                        controller.orderSelected(false)
                    }
                } else {
                    null
                },
            )
            if (isSortOpen) PopupMenu(sortEntries(controller)) { isSortOpen = false }
        }
        Pill(
            icon = InspectorIcons.sessions,
            description = stringResource(Res.string.inspector_sessions),
            isActive = isSessionsActive,
            onClick = { controller.sheet = InspectorSheet.SESSIONS },
        )
        AnimatedVisibility(
            visible = controller.settings.groupKey != null,
            enter = fadeIn(controlSpec()) + scaleIn(controlSpec()),
            exit = fadeOut(controlSpec()) + scaleOut(controlSpec()),
        ) {
            Box {
                Pill(
                    icon = InspectorIcons.group,
                    description = stringResource(Res.string.inspector_group_by),
                    isActive = true,
                    onClick = { isGroupOpen = true },
                )
                if (isGroupOpen) PopupMenu(groupEntries(controller, sectionIds)) { isGroupOpen = false }
            }
        }
        AnimatedVisibility(
            visible = controller.isSearching,
            enter = fadeIn(controlSpec()) + scaleIn(controlSpec()),
            exit = fadeOut(controlSpec()) + scaleOut(controlSpec()),
        ) {
            Pill(
                icon = InspectorIcons.gear,
                description = stringResource(Res.string.inspector_search_options),
                onClick = { controller.sheet = InspectorSheet.SEARCH_OPTIONS },
            )
        }
    }
}
