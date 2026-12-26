package org.abolestan.pulse.format

data class TextSpan(
    val start: Int,
    val end: Int,
    val kind: TokenKind,
)
