package org.abolestan.pulse

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.abolestan.pulse.ui.PulseContent
import org.abolestan.pulse.ui.state.InspectorController

@Composable
fun PulseScreen(
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) {
    val controller = remember {
        InspectorController(
            store = Pulse.store,
            platform = Pulse.platform,
            remoteLogger = Pulse.remoteLogger,
            delegate = Pulse.delegate,
        )
     }
    PulseContent(
        controller = controller,
        modifier = modifier,
        onClose = onClose,
    )
}
