package org.abolestan.pulsios.format

internal enum class TokenKind {
    PLAIN,
    PUNCTUATION,
    KEY,
    STRING,
    NUMBER,
    KEYWORD,
    TAG,
    ATTRIBUTE,
    HEADING,
    SECONDARY,
    ERROR,
}
