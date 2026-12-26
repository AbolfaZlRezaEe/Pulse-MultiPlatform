package org.abolestan.pulsios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import org.abolestan.pulsios.platform.DesktopOperatingSystem
import org.abolestan.pulsios.platform.rememberArchivePicker
import org.abolestan.pulsios.resources.*
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.awt.Image

/**
 * The viewer in its own window, with a menu to open session files.
 *
 * @param viewer the server to show. Call [PulsiosViewer.close] when done.
 * @param onCloseRequest called when the user closes the window.
 * @param iconImages window icons. When empty, the Pulsios icon is used, except on macOS.
 */
@Composable
fun PulsiosViewerWindow(
    viewer: PulsiosViewer,
    onCloseRequest: () -> Unit,
    iconImages: List<Image> = emptyList(),
) {
    val isMac = DesktopOperatingSystem.current == DesktopOperatingSystem.MAC_OS
    Window(
        onCloseRequest = onCloseRequest,
        title = stringResource(Res.string.inspector_viewer_title),
        icon = if (iconImages.isEmpty() && !isMac) painterResource(Res.drawable.svg_ic_pulsios_mark_small) else null,
        state = rememberWindowState(
            position = WindowPosition(Alignment.Center),
            size = DpSize(1180.dp, 780.dp),
        ),
    ) {
        LaunchedEffect(window) {
            if (iconImages.isNotEmpty()) window.iconImages = iconImages
        }
        val openFile = rememberArchivePicker { viewer.open(it.file.toFile()) }
        MenuBar {
            Menu(stringResource(Res.string.inspector_file)) {
                Item(
                    text = stringResource(Res.string.inspector_open_session_file),
                    shortcut = KeyShortcut(Key.O, meta = isMac, ctrl = !isMac),
                    onClick = openFile,
                )
            }
        }
        PulsiosViewerScreen(viewer)
    }
}
