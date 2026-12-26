package org.abolestan.pulsios

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.abolestan.pulsios.ui.PulsiosContent
import org.abolestan.pulsios.ui.state.InspectorController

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
