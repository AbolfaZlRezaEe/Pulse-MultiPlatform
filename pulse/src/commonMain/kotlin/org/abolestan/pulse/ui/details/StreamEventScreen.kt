package org.abolestan.pulse.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.abolestan.pulse.export.TextDocument
import org.abolestan.pulse.export.streamPayload
import org.abolestan.pulse.format.StyledContent
import org.abolestan.pulse.format.formatBytes
import org.abolestan.pulse.format.formatDateTime
import org.abolestan.pulse.model.stream.StreamDirection
import org.abolestan.pulse.model.stream.StreamEventRecord
import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_copy
import org.abolestan.pulse.resources.inspector_direction
import org.abolestan.pulse.resources.inspector_event_truncated
import org.abolestan.pulse.resources.inspector_kind
import org.abolestan.pulse.resources.inspector_payload
import org.abolestan.pulse.resources.inspector_received
import org.abolestan.pulse.resources.inspector_sent
import org.abolestan.pulse.resources.inspector_share
import org.abolestan.pulse.resources.inspector_share_as_text
import org.abolestan.pulse.resources.inspector_size
import org.abolestan.pulse.resources.inspector_time
import org.abolestan.pulse.ui.component.GlassButton
import org.abolestan.pulse.ui.component.MenuEntry
import org.abolestan.pulse.ui.component.NavigationBar
import org.abolestan.pulse.ui.component.PopupMenu
import org.abolestan.pulse.ui.state.InspectorController
import org.abolestan.pulse.ui.state.LocalInspectorScope
import org.abolestan.pulse.ui.theme.InspectorIcons
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.jetbrains.compose.resources.stringResource

private const val FILE_NAME = "event.txt"
private const val MIME_TYPE = "text/plain"

@Composable
internal fun StreamEventScreen(
    controller: InspectorController,
    event: StreamEventRecord,
) {
    val scope = LocalInspectorScope.current
    var isShareOpen by remember { mutableStateOf(false) }
    val direction = when (event.direction) {
        StreamDirection.SENT -> stringResource(Res.string.inspector_sent)
        StreamDirection.RECEIVED -> stringResource(Res.string.inspector_received)
        StreamDirection.LOCAL -> null
    }
    val rows = listOfNotNull(
        stringResource(Res.string.inspector_kind) to event.kind.title,
        direction?.let { stringResource(Res.string.inspector_direction) to it },
        stringResource(Res.string.inspector_time) to formatDateTime(event.createdAt),
        (stringResource(Res.string.inspector_size) to formatBytes(event.size)).takeIf { event.size > 0 },
    ) + event.attributes.map { it.key.title to it.value }
    val payloadTitle = stringResource(Res.string.inspector_payload)
    val truncated = stringResource(Res.string.inspector_event_truncated)
    val content by produceState<StyledContent?>(null, event) {
        value = withContext(controller.computeDispatcher) {
            val document = TextDocument()
            rows.forEach { (key, text) -> document.entry(key, text) }
            streamPayload(event)?.let {
                document.heading(payloadTitle)
                if (event.isTruncated) document.secondary(truncated)
                document.content(it)
            }
            document.build()
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalInspectorColors.current.background),
    ) {
        NavigationBar(
            title = event.title,
            onBack = { controller.backButtonClicked() },
        ) {
            Box {
                GlassButton(
                    icon = InspectorIcons.share,
                    description = stringResource(Res.string.inspector_share),
                    iconSize = 22.dp,
                ) { isShareOpen = true }
                if (isShareOpen) {
                    val copy = MenuEntry.Action(stringResource(Res.string.inspector_copy), InspectorIcons.copy) {
                        controller.platform.copyText(event.text.ifEmpty { event.binary ?: event.title })
                    }
                    val share = MenuEntry.Action(
                        title = stringResource(Res.string.inspector_share_as_text),
                        icon = InspectorIcons.share,
                    ) {
                        scope.launch {
                            controller.platform.shareFile(
                                name = FILE_NAME,
                                data = content?.text.orEmpty().encodeToByteArray(),
                                mimeType = MIME_TYPE,
                            )
                        }
                    }
                    PopupMenu(listOf(copy, share)) { isShareOpen = false }
                }
            }
        }
        TextViewer(
            content = content,
            dispatcher = controller.computeDispatcher,
        )
    }
}
