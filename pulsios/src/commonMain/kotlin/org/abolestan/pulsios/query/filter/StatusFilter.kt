package org.abolestan.pulsios.query.filter

internal enum class StatusFilter(val range: IntRange) {
    SUCCESS(200..299),
    REDIRECTS(300..399),
    CLIENT_ERRORS(400..499),
    SERVER_ERRORS(500..599),
    ALL_ERRORS(400..599),
}
