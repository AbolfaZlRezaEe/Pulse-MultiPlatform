package org.abolestan.pulsios.remote

/** The state of the server connection. */
internal enum class RemoteConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
}
