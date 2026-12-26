package org.abolestan.pulsios.ui.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import org.abolestan.pulsios.platform.rememberArchivePicker
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.SectionTitle
import org.abolestan.pulsios.ui.details.CardSeparator
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SessionFileSection(controller: InspectorController) {
    val colors = LocalInspectorColors.current
    val scope = rememberCoroutineScope()
    val openArchive = rememberArchivePicker { scope.launch { controller.openArchive(it) } }
    SectionTitle(stringResource(Res.string.inspector_session_files))
    Card {
        FormRow(
            onClick = {
                val session = controller.selectedSessions.singleOrNull() ?: controller.store.currentSessionId
                scope.launch { controller.exportSession(session) }
            },
        ) {
            Label(
                text = stringResource(Res.string.inspector_export_current_session),
                style = textStyle(size = 17, color = colors.accent),
                modifier = Modifier.weight(1f),
            )
        }
        CardSeparator()
        FormRow(onClick = openArchive) {
            Label(
                text = stringResource(Res.string.inspector_open_session_file),
                style = textStyle(size = 17, color = colors.accent),
                modifier = Modifier.weight(1f),
            )
        }
    }
}
