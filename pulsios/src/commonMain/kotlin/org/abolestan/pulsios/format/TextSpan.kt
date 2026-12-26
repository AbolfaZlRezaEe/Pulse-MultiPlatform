package org.abolestan.pulsios.format

data class TextSpan(
    val start: Int,
    val end: Int,
    val kind: TokenKind,
)
