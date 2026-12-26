package org.abolestan.pulsios.remote

import kotlinx.serialization.Serializable

@Serializable
data class RemoteSettings(
    val isEnabled: Boolean = false,
    val deviceId: String = "",
    val knownServers: List<String> = emptyList(),
    val keys: Map<String, String> = emptyMap(),
)
