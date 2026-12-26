package org.abolestan.pulsios.link

import androidx.compose.runtime.Immutable

@Immutable
internal data class ViewerEntry(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val isPaired: Boolean,
    val status: ViewerStatus,
)
