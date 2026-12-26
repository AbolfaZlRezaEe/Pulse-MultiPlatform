package org.abolestan.pulsios.viewer

import kotlinx.serialization.Serializable

@Serializable
internal data class ViewerSettings(
    val viewerId: String = "",
    val devices: List<PairedDevice> = emptyList(),
)
