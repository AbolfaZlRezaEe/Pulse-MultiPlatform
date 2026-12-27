package org.abolestan.pulsios.export

/** Export formats. `ARCHIVE` is a `.pulsios` file that the inspector and the viewer can open. */
internal enum class ShareFormat(
    val extension: String,
    val mimeType: String,
) {
    TEXT("txt", "text/plain"),
    HTML("html", "text/html"),
    PDF("pdf", "application/pdf"),
    CURL("sh", "text/plain"),
    HAR("har", "application/json"),
    ARCHIVE("pulsios", "application/octet-stream"),
}
