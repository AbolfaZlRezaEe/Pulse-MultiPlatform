package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** The kind of a request. [className] is the matching `URLSession` task name. */
@Serializable
enum class TaskType(val className: String) {
    DATA("URLSessionDataTask"),
    DOWNLOAD("URLSessionDownloadTask"),
    UPLOAD("URLSessionUploadTask"),
    STREAM("URLSessionStreamTask"),
    WEB_SOCKET("URLSessionWebSocketTask"),
}
