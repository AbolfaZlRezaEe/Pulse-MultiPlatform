package org.abolestan.pulsios.remote

data class RemoteBrowserError(
    val message: String,
    val isAccessDenied: Boolean,
)
