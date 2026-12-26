package org.abolestan.pulsios.format

internal data class Cookie(
    val name: String,
    val value: String,
    val domain: String = "",
    val path: String = "",
    val expires: String = "",
    val isSecure: Boolean = false,
    val isHttpOnly: Boolean = false,
)
