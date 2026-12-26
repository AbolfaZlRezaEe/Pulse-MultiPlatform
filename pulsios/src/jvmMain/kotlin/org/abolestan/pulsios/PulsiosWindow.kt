package org.abolestan.pulsios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import org.abolestan.pulsios.platform.DesktopOperatingSystem
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_window_title
import org.abolestan.pulsios.resources.svg_ic_pulsios_mark_small
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.awt.Image

/**
 * The inspector in its own desktop window.
 *
 * ```kotlin
 * application {
 *     var isPulsiosVisible by remember { mutableStateOf(true) }
 *     PulsiosWindow(isVisible = isPulsiosVisible, onCloseRequest = { isPulsiosVisible = false })
 * }
 * ```
 *
 * @param isVisible nothing is shown while `false`.
 * @param onCloseRequest called when the user closes the window. Set [isVisible] to `false` here.
 * @param iconImages window icons. When empty, the Pulsios icon is used, except on macOS.
 */
@Composable
fun PulsiosWindow(
    isVisible: Boolean,
    onCloseRequest: () -> Unit,
    iconImages: List<Image> = emptyList(),
) {
    if (!isVisible) return
    val size = remember { InspectorWindowSize.fit(InspectorWindowSize.workArea()) }
    Window(
        onCloseRequest = onCloseRequest,
        icon = if (iconImages.isEmpty() && DesktopOperatingSystem.current != DesktopOperatingSystem.MAC_OS) {
            painterResource(Res.drawable.svg_ic_pulsios_mark_small)
        } else {
            null
        },
        title = stringResource(Res.string.inspector_window_title),
        state = rememberWindowState(
            position = WindowPosition(Alignment.Center),
            size = DpSize(size.width.dp, size.height.dp),
        ),
    ) {
        LaunchedEffect(window) {
            if (iconImages.isNotEmpty()) window.iconImages = iconImages
        }
        PulsiosScreen()
    }
}
