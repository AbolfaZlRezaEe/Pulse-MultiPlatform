package org.abolestan.pulsios.ui.link

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import org.abolestan.pulsios.link.ViewerLink
import org.abolestan.pulsios.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PairingPresentation(link: ViewerLink) {
    val state by link.state.collectAsState()
    val pairing = state.pairing ?: return
    val canAccept = pairing.code.isNotEmpty() && !pairing.isAccepted && !pairing.isFailed
    CodeDialog(
        title = stringResource(Res.string.inspector_link_pairing, pairing.viewerName),
        text = stringResource(
            when {
                pairing.isFailed -> Res.string.inspector_link_failed
                pairing.isAccepted -> Res.string.inspector_link_waiting
                pairing.code.isEmpty() -> Res.string.inspector_link_preparing
                else -> Res.string.inspector_link_compare
            },
        ),
        code = if (pairing.isFailed) "" else pairing.code,
        dismissTitle = stringResource(Res.string.inspector_link_reject),
        onDismiss = { link.answerPairing(false) },
        confirmTitle = if (canAccept) stringResource(Res.string.inspector_link_accept) else null,
        onConfirm = { link.answerPairing(true) },
    )
}
