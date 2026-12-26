package org.abolestan.pulsios.ui.sheet

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.abolestan.pulsios.export.ShareFormat
import org.abolestan.pulsios.format.formatShortDate
import org.abolestan.pulsios.format.formatTimestamp
import org.abolestan.pulsios.format.localDateTime
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.platform.rememberArchivePicker
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.ui.component.BottomSheet
import org.abolestan.pulsios.ui.component.Checkbox
import org.abolestan.pulsios.ui.component.FormField
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.component.Placeholder
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.SectionTitle
import org.abolestan.pulsios.ui.component.Separator
import org.abolestan.pulsios.ui.component.SheetTextButton
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

private const val MINUTE = 60_000L

@Composable
private fun sessionTitle(session: SessionRecord): String {
    val now = Clock.System.now().toEpochMilliseconds()
    if (localDateTime(now).date != localDateTime(session.createdAt).date) {
        return formatShortDate(session.createdAt) + " " + formatTimestamp(session.createdAt).substringBeforeLast(':')
    }
    val minutes = (now - session.createdAt) / MINUTE
    return when {
        minutes < 1 -> stringResource(Res.string.inspector_just_now)
        minutes < 60 -> stringResource(Res.string.inspector_minutes_ago, minutes)
        else -> stringResource(Res.string.inspector_hours_ago, minutes / 60, minutes % 60)
    }
}

@Composable
internal fun SessionsSheet(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
) {
    val colors = LocalInspectorColors.current
    val scope = rememberCoroutineScope()
    var isEditing by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf(emptySet<String>()) }
    var term by remember { mutableStateOf("") }
    val numbers = remember(snapshot.sessions) {
        snapshot.sessions.groupBy { formatShortDate(it.createdAt) }.values.flatMap { day ->
            day.mapIndexed { index, session -> session.id to day.size - index }
        }.toMap()
    }
    val tasksCount = remember(snapshot.tasks) { snapshot.tasks.groupingBy { it.sessionId }.eachCount() }
    val messagesCount = remember(snapshot.messages) { snapshot.messages.groupingBy { it.sessionId }.eachCount() }
    val openArchive = rememberArchivePicker { scope.launch { controller.openArchive(it) } }
    val sessions = snapshot.sessions.filter {
        term.isEmpty() || formatShortDate(it.createdAt).contains(term, ignoreCase = true) ||
            it.appVersion.contains(term, ignoreCase = true) ||
            it.archiveName.orEmpty().contains(term, ignoreCase = true)
    }
    val groups = sessions.groupBy { formatShortDate(it.createdAt) }.entries.toList()

    fun share(ids: Set<String>) {
        val entries = snapshot.tasks.filter { it.sessionId in ids }.map { InspectorEntry.Task(it) } +
            snapshot.messages.filter { it.sessionId in ids }.map { InspectorEntry.Message(it) }
        scope.launch { controller.share(entries.sortedBy { it.createdAt }, ShareFormat.ARCHIVE) }
    }

    fun remove(ids: Set<String>) {
        controller.store.removeSessions(ids)
        controller.selectedSessions = (controller.selectedSessions - ids)
            .ifEmpty { setOf(controller.store.currentSessionId) }
        selection = emptySet()
    }

    BottomSheet(
        title = if (selection.isEmpty()) {
            stringResource(Res.string.inspector_sessions)
        } else {
            stringResource(Res.string.inspector_sessions_selected, selection.size)
        },
        onDismiss = controller::sheetDismissed,
        leading = {
            SheetTextButton(stringResource(Res.string.inspector_close), controller::sheetDismissed)
        },
        trailing = {
            SheetTextButton(
                text = stringResource(if (isEditing) Res.string.inspector_done else Res.string.inspector_select),
                onClick = {
                    isEditing = !isEditing
                    selection = emptySet()
                },
            )
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FormField(
                value = term,
                placeholder = stringResource(Res.string.inspector_search),
                onValueChange = { term = it },
                modifier = Modifier.weight(1f),
                isNumeric = false,
            )
            Box(modifier = Modifier.clickable(onClick = openArchive)) {
                Symbol(
                    icon = InspectorIcons.folder,
                    tint = colors.accent,
                    size = 24.dp,
                    description = stringResource(Res.string.inspector_open_archive),
                )
            }
        }
        if (sessions.isEmpty()) {
            Placeholder(
                icon = InspectorIcons.sessions,
                title = stringResource(Res.string.inspector_no_sessions),
            )
        }
        LazyColumn(modifier = Modifier.weight(1f)) {
            groups.forEach { (day, items) ->
                item(key = day) {
                    SectionTitle(day) {
                        if (isEditing) {
                            val ids = items.map { it.id }.toSet()
                            val isAll = selection.containsAll(ids)
                            Label(
                                text = stringResource(
                                    if (isAll) Res.string.inspector_deselect_all else Res.string.inspector_select_all,
                                ),
                                style = textStyle(size = 15, color = colors.accent),
                                modifier = Modifier.clickable {
                                    selection = if (isAll) selection - ids else selection + ids
                                },
                            )
                        }
                    }
                }
                items(items.size, key = { items[it].id }) { index ->
                    val session = items[index]
                    SessionRow(
                        session = session,
                        number = numbers.getValue(session.id),
                        messageCount = (tasksCount[session.id] ?: 0) + (messagesCount[session.id] ?: 0),
                        isCurrent = session.id == snapshot.currentSessionId,
                        isChecked = if (isEditing) session.id in selection else null,
                        isSelected = session.id in controller.selectedSessions,
                        onClick = {
                            if (isEditing) {
                                selection = if (session.id in selection) {
                                    selection - session.id
                                } else {
                                    selection + session.id
                                }
                            } else {
                                controller.selectedSessions = setOf(session.id)
                                controller.sheetDismissed()
                            }
                        },
                        onShare = { scope.launch { controller.exportSession(session.id) } },
                        onRemove = { remove(setOf(session.id)) },
                    )
                }
            }
        }
        if (isEditing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.clickable(enabled = selection.isNotEmpty()) { remove(selection) }) {
                    Symbol(
                        icon = InspectorIcons.trash,
                        tint = if (selection.isEmpty()) colors.tertiary else colors.red,
                        size = 24.dp,
                        description = stringResource(Res.string.inspector_delete),
                    )
                }
                val isAll = selection.size == sessions.size
                Label(
                    text = stringResource(
                        if (isAll) Res.string.inspector_deselect_all else Res.string.inspector_select_all,
                    ),
                    style = textStyle(size = 17, color = colors.accent),
                    modifier = Modifier.clickable {
                        selection = if (isAll) emptySet() else sessions.map { it.id }.toSet()
                    },
                )
                Box(modifier = Modifier.clickable(enabled = selection.isNotEmpty()) { share(selection) }) {
                    Symbol(
                        icon = InspectorIcons.share,
                        tint = if (selection.isEmpty()) colors.tertiary else colors.accent,
                        size = 24.dp,
                        description = stringResource(Res.string.inspector_share),
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionRow(
    session: SessionRecord,
    number: Int,
    messageCount: Int,
    isCurrent: Boolean,
    isChecked: Boolean?,
    isSelected: Boolean,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    var isMenuOpen by remember { mutableStateOf(false) }
    val entries = listOf(
        MenuEntry.Action(stringResource(Res.string.inspector_export_session), InspectorIcons.share, onClick = onShare),
        MenuEntry.Action(
            title = stringResource(
                if (isCurrent) Res.string.inspector_remove_logs else Res.string.inspector_delete,
            ),
            icon = InspectorIcons.trash,
            isDestructive = true,
            onClick = onRemove,
        ),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.card)
            .combinedClickable(onClick = onClick, onLongClick = { isMenuOpen = true }),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            isChecked?.let { Checkbox(it) }
            Label(
                text = stringResource(Res.string.inspector_session_number, number),
                style = textStyle(size = 13, color = colors.secondary),
            )
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Label(
                        text = sessionTitle(session),
                        style = textStyle(size = 17, color = colors.primary),
                        maxLines = 1,
                    )
                    session.archiveName?.let {
                        Label(
                            text = it,
                            style = textStyle(size = 13, color = colors.secondary),
                            maxLines = 1,
                        )
                    }
                }
                if (isCurrent) {
                    Label(
                        text = stringResource(Res.string.inspector_current_badge),
                        style = textStyle(size = 11, color = colors.secondary),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.fill)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            if (isSelected && isChecked == null) Symbol(InspectorIcons.checkCircleFill, colors.accent, 20.dp)
            Label("$messageCount", textStyle(size = 15, color = colors.secondary))
            Box(modifier = Modifier.clickable { isMenuOpen = true }) {
                Symbol(
                    icon = InspectorIcons.more,
                    tint = colors.secondary,
                    size = 18.dp,
                    description = stringResource(Res.string.inspector_more),
                )
                if (isMenuOpen) PopupMenu(entries) { isMenuOpen = false }
            }
        }
        Separator(Modifier.padding(start = 20.dp))
    }
}
