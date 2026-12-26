package org.abolestan.pulsios.search

internal enum class SearchScope(val title: String) {
    URL("URL"),
    RESPONSE_BODY("Response Body"),
    REQUEST_BODY("Request Body"),
    QUERY("Query"),
    RESPONSE_HEADERS("Response Headers"),
    REQUEST_HEADERS("Request Headers"),
    STREAM_EVENTS("Stream Events"),
    MESSAGE("Message"),
}
