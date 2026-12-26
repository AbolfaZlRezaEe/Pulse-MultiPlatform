package org.abolestan.pulsios.format

private val reasons = mapOf(
    100 to "Continue", 101 to "Switching Protocols", 200 to "OK", 201 to "Created", 202 to "Accepted",
    203 to "Non-Authoritative Information", 204 to "No Content", 205 to "Reset Content", 206 to "Partial Content",
    300 to "Multiple Choices", 301 to "Moved Permanently", 302 to "Found", 303 to "See Other", 304 to "Not Modified",
    307 to "Temporary Redirect", 308 to "Permanent Redirect", 400 to "Bad Request", 401 to "Unauthorized",
    402 to "Payment Required", 403 to "Forbidden", 404 to "Not Found", 405 to "Method Not Allowed",
    406 to "Not Acceptable", 407 to "Proxy Authentication Required", 408 to "Request Timeout", 409 to "Conflict",
    410 to "Gone", 411 to "Length Required", 412 to "Precondition Failed", 413 to "Payload Too Large",
    414 to "URI Too Long", 415 to "Unsupported Media Type", 416 to "Range Not Satisfiable",
    417 to "Expectation Failed", 418 to "Teapot", 422 to "Unprocessable Entity", 423 to "Locked",
    424 to "Failed Dependency", 425 to "Too Early", 426 to "Upgrade Required", 428 to "Precondition Required",
    429 to "Too many requests", 431 to "Request Header Fields Too Large", 451 to "Unavailable for Legal Reasons",
    500 to "Internal Server Error", 501 to "Not Implemented", 502 to "Bad Gateway", 503 to "Service Unavailable",
    504 to "Gateway Timeout", 505 to "HTTP Version Not Supported", 511 to "Network Authentication Required",
)

internal fun statusReason(code: Int): String = reasons[code] ?: when (code / 100) {
    1 -> "Informational"
    2 -> "Success"
    3 -> "Redirection"
    4 -> "Client Error"
    5 -> "Server Error"
    else -> "Unknown"
}

internal fun statusDescription(code: Int): String = if (code == 0) "Success" else "$code ${statusReason(code)}"
