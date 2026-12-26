package org.abolestan.pulsios.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.abolestan.pulsios.platform.InspectorPlatform
import org.abolestan.pulsios.platform.rememberArchivePicker
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.store.InspectorStore
import org.abolestan.pulsios.ui.PulsiosContent
import org.abolestan.pulsios.ui.component.MessageDialog
import org.abolestan.pulsios.ui.link.CodeDialog
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.jetbrains.compose.resources.stringResource
import java.io.File
import java.net.URI

@Composable
internal fun ViewerContent(
    controller: ViewerController,
    platform: InspectorPlatform,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInspectorColors.current
    val scope = rememberCoroutineScope()
    val open: (File) -> Unit = { file -> scope.launch { controller.open(file) } }
    val openFile = rememberArchivePicker { open(it.file.toFile()) }
    val currentOpen by rememberUpdatedState(open)
    val dropTarget = remember {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val files = (event.dragData() as? DragData.FilesList)?.readFiles().orEmpty()
                files.forEach { uri -> runCatching { File(URI(uri)) }.getOrNull()?.let(currentOpen) }
                return files.isNotEmpty()
            }
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .dragAndDropTarget(
                shouldStartDragAndDrop = { true },
                target = dropTarget,
            ),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            ViewerSidebar(controller, openFile)
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(colors.separator),
            )
            Box(modifier = Modifier.weight(1f)) { Selection(controller, platform) }
        }
        ViewerDialogs(controller)
    }
}

@Composable
private fun Selection(
    controller: ViewerController,
    platform: InspectorPlatform,
) {
    val state by controller.server.state.collectAsState()
    val files by controller.files.files.collectAsState()
    val file = files.firstOrNull { it.id == controller.selectedFileId }
    val device = state.devices.firstOrNull { it.id == controller.selectedDeviceId }
    val isNothingSelected = controller.selectedDeviceId == null && controller.selectedFileId == null
    val firstDeviceId = state.devices.firstOrNull()?.id
    LaunchedEffect(isNothingSelected, firstDeviceId) {
        if (isNothingSelected) firstDeviceId?.let(controller::deviceSelected)
    }
    when {
        file != null -> key(file.id) { Console(file.store, platform, file.sessionIds) }
        device != null -> key(device.id, device.sessionId) {
            val store = remember { controller.server.store(device.id) }
            if (store != null) Console(store, platform, setOf(store.currentSessionId))
        }
        else -> ViewerWelcome()
    }
}

@Composable
private fun Console(
    store: InspectorStore,
    platform: InspectorPlatform,
    sessionIds: Set<String>,
) {
    val controller = remember(store) {
        InspectorController(
            store = store,
            platform = platform,
        ).also { it.selectedSessions = sessionIds }
    }
    PulsiosContent(controller)
}

@Composable
private fun ViewerDialogs(controller: ViewerController) {
    val state by controller.server.state.collectAsState()
    val request = state.requests.firstOrNull()
    val unpaired = controller.unpairedDevice
    if (request != null) {
        CodeDialog(
            title = stringResource(
                Res.string.inspector_viewer_request,
                "${request.appName} (${request.deviceName}, ${request.platform})",
            ),
            text = stringResource(
                if (request.isAccepted) {
                    Res.string.inspector_viewer_waiting
                } else {
                    Res.string.inspector_viewer_compare
                },
            ),
            code = request.code,
            dismissTitle = stringResource(Res.string.inspector_viewer_reject),
            onDismiss = { controller.server.answer(request.id, false) },
            confirmTitle = if (request.isAccepted) null else stringResource(Res.string.inspector_viewer_accept),
            onConfirm = { controller.server.answer(request.id, true) },
        )
    } else if (unpaired != null) {
        CodeDialog(
            title = stringResource(Res.string.inspector_viewer_unpair_title, unpaired.appName),
            text = stringResource(Res.string.inspector_viewer_unpair_text),
            dismissTitle = stringResource(Res.string.inspector_cancel),
            onDismiss = controller::unpairDismissed,
            confirmTitle = stringResource(Res.string.inspector_link_unpair),
            onConfirm = controller::unpairConfirmed,
        )
    }
    if (controller.isOpenFailed) {
        MessageDialog(
            title = stringResource(Res.string.inspector_open_archive_title),
            text = stringResource(Res.string.inspector_viewer_open_failed),
            onDismiss = controller::openFailureShown,
        )
    }
}
