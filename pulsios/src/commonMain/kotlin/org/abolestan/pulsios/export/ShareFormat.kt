package org.abolestan.pulsios.export

enum class ShareFormat(
    val extension: String,
    val mimeType: String,
) {
    TEXT("txt", "text/plain"),
    HTML("html", "text/html"),
    PDF("pdf", "application/pdf"),
    CURL("sh", "text/plain"),
    HAR("har", "application/json"),
    ARCHIVE("pulse", "application/octet-stream"),
}
