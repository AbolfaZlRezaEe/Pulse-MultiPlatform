package org.abolestan.pulsios.ui.state

internal enum class TextSource {
    REQUEST_BODY,
    RESPONSE_BODY,
    REQUEST_HEADERS,
    RESPONSE_HEADERS,
    REQUEST_DETAILS,
    CURL,
    ERROR_DETAILS,
    STREAM_EVENTS,
}
