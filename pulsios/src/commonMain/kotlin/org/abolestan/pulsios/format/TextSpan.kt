package org.abolestan.pulsios.format

internal data class TextSpan(
    val start: Int,
    val end: Int,
    val kind: TokenKind,
)
