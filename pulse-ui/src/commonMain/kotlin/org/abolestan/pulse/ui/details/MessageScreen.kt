package org.abolestan.pulse.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.abolestan.pulse.format.StyledContent
import org.abolestan.pulse.format.formatDateTime
import org.abolestan.pulse.model.LogMessageRecord
import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_date
import org.abolestan.pulse.resources.inspector_details
import org.abolestan.pulse.resources.inspector_details_message
import org.abolestan.pulse.resources.inspector_file
import org.abolestan.pulse.resources.inspector_function
import org.abolestan.pulse.resources.inspector_label
import org.abolestan.pulse.resources.inspector_level
import org.abolestan.pulse.resources.inspector_line
import org.abolestan.pulse.resources.inspector_message
import org.abolestan.pulse.resources.inspector_metadata
import org.abolestan.pulse.resources.inspector_summary
import org.abolestan.pulse.ui.component.Card
import org.abolestan.pulse.ui.component.FormRow
import org.abolestan.pulse.ui.component.GlassButton
import org.abolestan.pulse.ui.component.Label
import org.abolestan.pulse.ui.component.NavigationBar
import org.abolestan.pulse.ui.component.SectionTitle
import org.abolestan.pulse.ui.state.InspectorController
import org.abolestan.pulse.ui.state.InspectorRoute
import org.abolestan.pulse.ui.theme.InspectorIcons
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MessageScreen(
    controller: InspectorController,
    message: LogMessageRecord,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalInspectorColors.current.background),
    ) {
        NavigationBar(
            title = stringResource(Res.string.inspector_message),
            onBack = { controller.backButtonClicked() },
        ) {
            GlassButton(
                icon = InspectorIcons.infoCircle,
                description = stringResource(Res.string.inspector_details_message),
                iconSize = 22.dp,
            ) { controller.open(InspectorRoute.MessageDetails(message.id)) }
        }
        TextViewer(
            content = remember(message.text) { StyledContent(message.text) },
            dispatcher = controller.computeDispatcher,
        )
    }
}

@Composable
internal fun MessageDetailsScreen(
    controller: InspectorController,
    message: LogMessageRecord,
) {
    val colors = LocalInspectorColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground),
    ) {
        NavigationBar(
            title = stringResource(Res.string.inspector_details_message),
            onBack = { controller.backButtonClicked() },
            background = colors.groupedBackground,
        )
        val sections = listOf(
            stringResource(Res.string.inspector_summary) to listOf(
                stringResource(Res.string.inspector_date) to formatDateTime(message.createdAt),
                stringResource(Res.string.inspector_level) to message.level.name.lowercase(),
                stringResource(Res.string.inspector_label) to message.label,
            ),
            stringResource(Res.string.inspector_details) to listOf(
                stringResource(Res.string.inspector_file) to message.file,
                stringResource(Res.string.inspector_function) to message.function,
                stringResource(Res.string.inspector_line) to message.line.takeIf { it > 0 }?.toString().orEmpty(),
            ),
            stringResource(Res.string.inspector_metadata) to message.metadata.toList().sortedBy { it.first },
        ).filter { (_, rows) -> rows.isNotEmpty() }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            sections.forEach { (title, rows) -> DetailsSection(title, rows) }
        }
    }
}

@Composable
private fun DetailsSection(
    title: String,
    rows: List<Pair<String, String>>,
) {
    val colors = LocalInspectorColors.current
    SectionTitle(title)
    Card {
        rows.forEach { (key, value) ->
            FormRow {
                Label(key, textStyle(size = 17, color = colors.primary))
                Label(
                    text = value.ifEmpty { "–" },
                    style = textStyle(size = 17, color = colors.secondary)
                        .copy(textAlign = TextAlign.End),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 8.dp),
                )
            }
        }
    }
}
