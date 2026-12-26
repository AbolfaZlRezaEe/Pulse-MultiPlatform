package org.abolestan.pulsios.viewer

import kotlinx.serialization.Serializable
import org.abolestan.pulsios.model.SessionRecord

@Serializable
internal data class PairedDevice(
    val id: String,
    val key: String,
    val platform: String,
    val session: SessionRecord,
)
