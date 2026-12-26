package org.abolestan.pulsios.ui.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.ui.component.BottomSheet
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.Picker
import org.abolestan.pulsios.ui.component.SheetTextButton
import org.abolestan.pulsios.ui.details.CardSeparator
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorSheet
import org.abolestan.pulsios.ui.state.LevelSelection
import org.abolestan.pulsios.ui.state.ShareOutput
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ShareSheet(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
) {
    val colors = LocalInspectorColors.current
    val scope = rememberCoroutineScope()
    var levels by remember { mutableStateOf(LevelSelection.ALL) }
    var isExporting by remember { mutableStateOf(false) }
    val sessions = controller.selectedSessions
    val output = controller.settings.shareOutput
    val entries = remember(snapshot, sessions, levels) {
        (
            snapshot.tasks.map { InspectorEntry.Task(it) } + snapshot.messages.map { InspectorEntry.Message(it) }
            )
            .filter { sessions.isEmpty() || it.sessionId in sessions }
            .filter { matches(it, levels) }
            .sortedBy { it.createdAt }
    }
    val levelTitles = mapOf(
        LevelSelection.ALL to stringResource(Res.string.inspector_levels_all),
        LevelSelection.ERRORS to stringResource(Res.string.inspector_levels_errors),
        LevelSelection.WARNINGS_AND_ERRORS to stringResource(Res.string.inspector_levels_warnings),
    )
    val outputTitles = mapOf(
        ShareOutput.ARCHIVE to stringResource(Res.string.inspector_output_archive),
        ShareOutput.PLAIN_TEXT to stringResource(Res.string.inspector_output_plain_text),
        ShareOutput.HTML to stringResource(Res.string.inspector_output_html),
        ShareOutput.HAR to stringResource(Res.string.inspector_output_har),
    )
    BottomSheet(
        title = stringResource(Res.string.inspector_share_logs),
        onDismiss = controller::sheetDismissed,
        leading = { SheetTextButton(stringResource(Res.string.inspector_cancel), controller::sheetDismissed) },
    ) {
        Card {
            FormRow(onClick = { controller.sheet = InspectorSheet.SESSIONS }) {
                Label(
                    text = stringResource(Res.string.inspector_sessions),
                    style = textStyle(size = 17, color = colors.primary),
                    modifier = Modifier.weight(1f),
                )
                Label(
                    text = "${sessions.size.takeIf { it > 0 } ?: snapshot.sessions.size}",
                    style = textStyle(size = 17, color = colors.secondary),
                )
            }
            CardSeparator()
            FormRow {
                Label(
                    text = stringResource(Res.string.inspector_log_levels),
                    style = textStyle(size = 17, color = colors.primary),
                    modifier = Modifier.weight(1f),
                )
                Picker(levels, LevelSelection.entries, { levelTitles.getValue(it) }) { levels = it }
            }
            CardSeparator()
            FormRow {
                Label(
                    text = stringResource(Res.string.inspector_output),
                    style = textStyle(size = 17, color = colors.primary),
                    modifier = Modifier.weight(1f),
                )
                Picker(output, ShareOutput.entries, { outputTitles.getValue(it) }) { selected ->
                    controller.updateSettings { it.copy(shareOutput = selected) }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            val isEnabled = entries.isNotEmpty() && !isExporting
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(if (isEnabled) colors.accent else colors.gray3)
                    .clickable(enabled = isEnabled) {
                        isExporting = true
                        scope.launch {
                            try {
                                controller.share(entries, output.format)
                            } finally {
                                isExporting = false
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Label(
                    text = stringResource(
                        if (isExporting) Res.string.inspector_exporting else Res.string.inspector_share,
                    ),
                    style = textStyle(
                        size = 17,
                        color = colors.onAccent,
                        weight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}

private fun matches(
    entry: InspectorEntry,
    levels: LevelSelection,
): Boolean = when (levels) {
    LevelSelection.ALL -> true
    LevelSelection.ERRORS -> when (entry) {
        is InspectorEntry.Task -> entry.task.state == TaskState.FAILURE
        is InspectorEntry.Message -> entry.message.level >= LogLevel.ERROR
    }
    LevelSelection.WARNINGS_AND_ERRORS -> when (entry) {
        is InspectorEntry.Task -> entry.task.state == TaskState.FAILURE
        is InspectorEntry.Message -> entry.message.level >= LogLevel.WARNING
    }
}
