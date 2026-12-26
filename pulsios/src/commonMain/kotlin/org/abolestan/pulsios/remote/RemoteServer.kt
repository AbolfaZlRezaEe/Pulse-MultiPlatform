package org.abolestan.pulsios.remote

import androidx.compose.runtime.Immutable

/** A server on the local network. */
@Immutable
internal data class RemoteServer(
    val name: String,
    val isProtected: Boolean = false,
    val host: String = "",
    val port: Int = 0,
)
