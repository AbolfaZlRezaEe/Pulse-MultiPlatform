package org.abolestan.pulsios.viewer

import androidx.compose.runtime.Immutable

@Immutable
internal data class ViewerServerState(
    val name: String = "",
    val port: Int = 0,
    val addresses: List<String> = emptyList(),
    val devices: List<ViewerDevice> = emptyList(),
    val requests: List<PairRequest> = emptyList(),
    val isFailed: Boolean = false,
)
