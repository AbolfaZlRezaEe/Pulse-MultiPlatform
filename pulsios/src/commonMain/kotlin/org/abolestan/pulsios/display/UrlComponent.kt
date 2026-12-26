package org.abolestan.pulsios.display

/** A part of a URL. A password is always shown as `_`. */
enum class UrlComponent {
    SCHEME,
    USER,
    PASSWORD,
    HOST,
    PORT,
    PATH,
    QUERY,
    FRAGMENT,
}
