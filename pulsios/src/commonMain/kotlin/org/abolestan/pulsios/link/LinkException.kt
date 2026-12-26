package org.abolestan.pulsios.link

internal class LinkException(
    message: String,
    val isRefused: Boolean = false,
) : Exception(message)
