package org.abolestan.pulsios.ktor

import io.ktor.websocket.DefaultWebSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.FrameType
import io.ktor.websocket.WebSocketSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.stream.WebSocketCapture
import org.abolestan.pulsios.stream.WebSocketFrameType
import org.abolestan.pulsios.stream.WebSocketMessage
import kotlin.concurrent.Volatile

internal class KtorSocket(
    private val recorder: NetworkRecorder,
    id: String,
    url: String,
    private val response: ResponseRecord?,
    private val job: Job,
    private val onFinish: (Throwable?) -> Unit,
) {
    private val capture = WebSocketCapture(
        recorder = recorder,
        id = id,
        url = url,
    )

    @Volatile
    private var isClosed = false

    fun wrap(session: WebSocketSession): WebSocketSession {
        capture.open(response)
        job.invokeOnCompletion(::finish)
        return if (session is DefaultWebSocketSession) {
            RecordedDefaultWebSocketSession(session, this)
        } else {
            RecordedWebSocketSession(session, this)
        }
    }

    fun sent(frame: Frame) = record(frame, StreamDirection.SENT)

    fun received(frame: Frame) = record(frame, StreamDirection.RECEIVED)

    fun finish(cause: Throwable?) {
        if (!isClosed && cause != null && cause !is CancellationException) {
            capture.fail(cause.toString())
        }
        onFinish(cause.takeUnless { isClosed })
    }

    private fun record(
        frame: Frame,
        direction: StreamDirection,
    ) {
        val limit = recorder.streamPayloadLimit.toInt()
        val size = frame.data.size
        val payload = frame.data.copyOf(minOf(size, limit))
        val type = when (frame.frameType) {
            FrameType.TEXT -> WebSocketFrameType.TEXT
            FrameType.BINARY -> WebSocketFrameType.BINARY
            FrameType.CLOSE -> WebSocketFrameType.CLOSE
            FrameType.PING -> WebSocketFrameType.PING
            FrameType.PONG -> WebSocketFrameType.PONG
        }
        capture.record {
            listOf(
                WebSocketMessage(
                    type = type,
                    direction = direction,
                    payload = payload,
                    size = size.toLong(),
                ),
            )
        }
        if (type == WebSocketFrameType.CLOSE) {
            isClosed = true
            onFinish(null)
        }
    }
}
