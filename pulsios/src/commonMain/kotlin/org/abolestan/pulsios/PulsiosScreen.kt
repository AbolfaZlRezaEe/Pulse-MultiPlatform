package org.abolestan.pulsios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.abolestan.pulsios.ui.PulsiosContent
import org.abolestan.pulsios.ui.state.InspectorController

/**
 * The inspector as a composable, for Android, iOS and desktop. It starts Pulsios if needed and draws nothing if Pulsios
 * cannot start. Call it from your own navigation, dialog or window.
 *
 * On Android the library also adds a launcher shortcut and a notification that open it, and on desktop `PulsiosWindow`
 * shows it in a window.
 *
 * ```kotlin
 * PulsiosScreen(onClose = { navController.popBackStack() })
 * ```
 *
 * @param modifier applied to the root of the screen.
 * @param onClose called when the user closes the inspector. With `null` there is no close button.
 */
@Composable
fun PulsiosScreen(
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) {
    remember { Pulsios.start() }
    if (!Pulsios.isStarted) return
    val controller = remember {
        InspectorController(
            store = Pulsios.store,
            platform = Pulsios.platform,
            remoteLogger = Pulsios.remoteLogger,
            delegate = Pulsios.delegate,
        ).also { it.viewerLink = Pulsios.viewerLink }
    }
    PulsiosContent(
        controller = controller,
        modifier = modifier,
        onClose = onClose,
    )
}
