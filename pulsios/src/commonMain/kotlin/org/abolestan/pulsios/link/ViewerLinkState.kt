package org.abolestan.pulsios.link

import androidx.compose.runtime.Immutable

@Immutable
internal data class ViewerLinkState(
    val isEnabled: Boolean = true,
    val viewers: List<ViewerEntry> = emptyList(),
    val pairing: PairingPrompt? = null,
    val dismissedViewerIds: Set<String> = emptySet(),
    val isAccessDenied: Boolean = false,
    val isAddressFailed: Boolean = false,
) {
    val newViewer: ViewerEntry?
        get() = viewers.firstOrNull {
            !it.isPaired && it.status == ViewerStatus.AVAILABLE && it.id !in dismissedViewerIds
        }
}
