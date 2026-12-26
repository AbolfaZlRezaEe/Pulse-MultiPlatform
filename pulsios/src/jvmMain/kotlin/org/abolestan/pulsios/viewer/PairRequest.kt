package org.abolestan.pulsios.viewer

import androidx.compose.runtime.Immutable

@Immutable
internal data class PairRequest(
    val id: String,
    val deviceName: String,
    val appName: String,
    val platform: String,
    val code: String,
    val isAccepted: Boolean = false,
)
