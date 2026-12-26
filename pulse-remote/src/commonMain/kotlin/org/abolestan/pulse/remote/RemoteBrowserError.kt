package org.abolestan.pulse.remote

data class RemoteBrowserError(
    val message: String,
    val isAccessDenied: Boolean,
)
