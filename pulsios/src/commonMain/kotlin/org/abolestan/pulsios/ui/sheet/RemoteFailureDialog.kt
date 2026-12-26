package org.abolestan.pulsios.ui.sheet

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_remote_connection_failed
import org.abolestan.pulsios.resources.inspector_remote_error
import org.abolestan.pulsios.resources.inspector_remote_password_failed
import org.abolestan.pulsios.ui.component.MessageDialog
import org.abolestan.pulsios.ui.motion.Presentation
import org.abolestan.pulsios.ui.state.InspectorController
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RemoteFailureDialog(controller: InspectorController) {
    val state by controller.remoteState.collectAsState()
    Presentation(state.failure) { failure ->
        MessageDialog(
            title = stringResource(Res.string.inspector_remote_error),
            text = stringResource(
                if (failure.isProtected) {
                    Res.string.inspector_remote_password_failed
                } else {
                    Res.string.inspector_remote_connection_failed
                },
            ),
            onDismiss = { controller.remoteLogger?.failureShown() },
        )
    }
}
