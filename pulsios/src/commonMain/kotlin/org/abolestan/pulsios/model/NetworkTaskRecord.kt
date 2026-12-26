package org.abolestan.pulsios.model

import org.abolestan.pulsios.model.stream.StreamSummary
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * A stored request with its result. All values are already redacted.
 *
 * @property createdAt time in milliseconds since the epoch.
 * @property originalRequest the request as the app made it.
 * @property currentRequest the request as it was last sent, for example after a redirect.
 * @property completedUnitCount bytes done while running.
 * @property totalUnitCount bytes expected while running, or 0 if unknown.
 * @property stream set for server sent events, WebSocket, Socket.IO and MQTT.
 */
@Immutable
@Serializable
data class NetworkTaskRecord(
    val id: String,
    val sessionId: String,
    val createdAt: Long,
    val taskType: TaskType,
    val originalRequest: RequestRecord,
    val currentRequest: RequestRecord? = null,
    val state: TaskState = TaskState.PENDING,
    val response: ResponseRecord? = null,
    val error: ErrorRecord? = null,
    val durationMillis: Long = 0,
    val requestBodySize: Long = 0,
    val responseBodySize: Long = 0,
    val requestBody: BodyRecord? = null,
    val responseBody: BodyRecord? = null,
    val metrics: MetricsRecord? = null,
    val completedUnitCount: Long = 0,
    val totalUnitCount: Long = 0,
    val isPinned: Boolean = false,
    val isFromCache: Boolean = false,
    val stream: StreamSummary? = null,
) {
    val url: String
        get() = originalRequest.url

    val method: String
        get() = originalRequest.method

    val statusCode: Int
        get() = response?.statusCode ?: 0

    internal fun interrupted(): NetworkTaskRecord =
        if (state == TaskState.PENDING) {
            copy(state = TaskState.FAILURE)
        } else {
            this
        }
}
