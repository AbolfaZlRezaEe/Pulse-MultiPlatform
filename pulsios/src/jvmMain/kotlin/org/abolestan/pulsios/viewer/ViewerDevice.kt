package org.abolestan.pulsios.viewer

import androidx.compose.runtime.Immutable

@Immutable
internal data class ViewerDevice(
    val id: String,
    val deviceName: String,
    val appName: String,
    val platform: String,
    val systemName: String,
    val sessionId: String,
    val isOnline: Boolean,
)
