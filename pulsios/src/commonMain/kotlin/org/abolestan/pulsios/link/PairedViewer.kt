package org.abolestan.pulsios.link

import kotlinx.serialization.Serializable

@Serializable
internal data class PairedViewer(
    val id: String,
    val name: String,
    val key: String,
    val host: String = "",
    val port: Int = 0,
)
