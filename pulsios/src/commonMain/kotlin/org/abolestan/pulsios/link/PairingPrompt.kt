package org.abolestan.pulsios.link

import androidx.compose.runtime.Immutable

@Immutable
internal data class PairingPrompt(
    val viewerName: String,
    val code: String = "",
    val isAccepted: Boolean = false,
    val isFailed: Boolean = false,
)
