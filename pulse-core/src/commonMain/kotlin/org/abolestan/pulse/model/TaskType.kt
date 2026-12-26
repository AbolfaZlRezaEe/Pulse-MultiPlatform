package org.abolestan.pulse.model

import kotlinx.serialization.Serializable

@Serializable
enum class TaskType(val className: String) {
    DATA("URLSessionDataTask"),
    DOWNLOAD("URLSessionDownloadTask"),
    UPLOAD("URLSessionUploadTask"),
    STREAM("URLSessionStreamTask"),
    WEB_SOCKET("URLSessionWebSocketTask"),
}
