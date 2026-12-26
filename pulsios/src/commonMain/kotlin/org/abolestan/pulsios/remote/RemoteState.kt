package org.abolestan.pulsios.remote

import androidx.compose.runtime.Immutable

/** The state of remote logging. */
@Immutable
internal data class RemoteState(
    val isEnabled: Boolean = false,
    val servers: List<RemoteServer> = emptyList(),
    val browserError: RemoteBrowserError? = null,
    val selectedServer: String? = null,
    val connection: RemoteConnectionState = RemoteConnectionState.DISCONNECTED,
    val isOpenOnMacSupported: Boolean = false,
    val failure: RemoteFailure? = null,
) {
    val canOpenOnMac: Boolean
        get() = connection == RemoteConnectionState.CONNECTED && isOpenOnMacSupported
}
