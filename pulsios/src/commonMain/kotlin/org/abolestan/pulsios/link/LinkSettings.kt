package org.abolestan.pulsios.link

import kotlinx.serialization.Serializable

@Serializable
internal data class LinkSettings(
    val deviceId: String = "",
    val isEnabled: Boolean = true,
    val viewers: List<PairedViewer> = emptyList(),
    val addresses: List<String> = emptyList(),
)
