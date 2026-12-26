package org.abolestan.pulsios.remote

/** Why searching for servers failed. */
data class RemoteBrowserError(
    val message: String,
    val isAccessDenied: Boolean,
)
