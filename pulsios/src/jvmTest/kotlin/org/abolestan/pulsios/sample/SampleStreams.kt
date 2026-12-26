package org.abolestan.pulsios.sample

import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.model.stream.StreamProtocol
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.stream.EventStreamCapture
import org.abolestan.pulsios.stream.StreamEvent
import org.abolestan.pulsios.stream.WebSocketCapture
import org.abolestan.pulsios.stream.WebSocketFrameType
import org.abolestan.pulsios.stream.WebSocketMessage

object SampleStreams {
    const val EVENT_STREAM_URL = "https://api.example.com/api/chats/12/messages"
    const val WEB_SOCKET_URL = "wss://echo.example.com/live"
    const val SOCKET_IO_URL = "wss://rooms.example.com/socket.io/?EIO=4&transport=websocket"
    const val MQTT_URL = "mqtts://broker.example.com:8883"

    fun fill(recorder: NetworkRecorder) {
        eventStream(recorder)
        webSocket(recorder)
        socketIo(recorder)
        mqtt(recorder)
    }

    private fun eventStream(recorder: NetworkRecorder) {
        val id = recorder.start(RequestRecord(EVENT_STREAM_URL, "POST"))
        val response = ResponseRecord(200, mapOf("Content-Type" to "text/event-stream"))
        val body = """
            event: status
            data: {"message":"Thinking"}

            : heartbeat

            id: 1
            event: chunk
            data: {"chunk":"Hello"}

            id: 2
            event: chunk
            data: {"chunk":" world"}

            id: 3
            event: done
            data: {"answer":"Hello world","token":"secret-token"}


        """.trimIndent().encodeToByteArray()
        val capture = EventStreamCapture(
            recorder = recorder,
            id = id,
            response = response,
        )
        capture.receive(body)
        capture.finish()
        recorder.complete(id, TaskCompletion(response = response, responseBody = body))
    }

    private fun webSocket(recorder: NetworkRecorder) {
        val id = recorder.start(RequestRecord(WEB_SOCKET_URL, "GET"), TaskType.WEB_SOCKET)
        val capture = WebSocketCapture(
            recorder = recorder,
            id = id,
            url = WEB_SOCKET_URL,
        )
        capture.open(ResponseRecord(101, mapOf("Upgrade" to "websocket")))
        listOf(
            message(StreamDirection.SENT, """{"type":"subscribe","channel":"prices"}"""),
            message(StreamDirection.RECEIVED, """{"type":"price","value":42.5}"""),
            WebSocketMessage(WebSocketFrameType.PING, StreamDirection.RECEIVED),
            WebSocketMessage(WebSocketFrameType.PONG, StreamDirection.SENT),
            WebSocketMessage(WebSocketFrameType.BINARY, StreamDirection.RECEIVED, byteArrayOf(0, 1, 2, -1)),
        ).forEach { capture.record { listOf(it) } }
    }

    private fun socketIo(recorder: NetworkRecorder) {
        val id = recorder.start(RequestRecord(SOCKET_IO_URL, "GET"), TaskType.WEB_SOCKET)
        val capture = WebSocketCapture(
            recorder = recorder,
            id = id,
            url = SOCKET_IO_URL,
        )
        capture.open(ResponseRecord(101, mapOf("Upgrade" to "websocket")))
        listOf(
            message(StreamDirection.RECEIVED, """0{"sid":"lv_VI97HAXpY6yYWAAAC","pingInterval":25000}"""),
            message(StreamDirection.SENT, """40/chat,{"token":"secret-token"}"""),
            message(StreamDirection.SENT, """42/chat,7["join",{"room":"general"}]"""),
            message(StreamDirection.RECEIVED, """43/chat,7[{"members":3}]"""),
            message(StreamDirection.RECEIVED, """42/chat,["typing","Alex"]"""),
            message(StreamDirection.RECEIVED, "2"),
            message(StreamDirection.SENT, "3"),
        ).forEach { capture.record { listOf(it) } }
    }

    private fun mqtt(recorder: NetworkRecorder) {
        val id = recorder.start(RequestRecord(MQTT_URL, "CONNECT"), TaskType.STREAM)
        recorder.openStream(id, StreamProtocol.MQTT)
        listOf(
            StreamEvent(
                kind = StreamEventKind.CONNECT,
                direction = StreamDirection.SENT,
                attributes = mapOf(StreamAttribute.CLIENT_ID to "device-1"),
            ),
            StreamEvent(
                kind = StreamEventKind.SUBSCRIBE,
                direction = StreamDirection.SENT,
                name = "home/+/temperature",
                attributes = mapOf(StreamAttribute.QOS to "1"),
            ),
            StreamEvent(
                kind = StreamEventKind.PUBLISH,
                direction = StreamDirection.RECEIVED,
                name = "home/kitchen/temperature",
                payload = """{"celsius":21.4}""".encodeToByteArray(),
                attributes = mapOf(StreamAttribute.QOS to "1", StreamAttribute.RETAINED to "true"),
            ),
            StreamEvent(
                kind = StreamEventKind.DISCONNECT,
                direction = StreamDirection.LOCAL,
            ),
        ).forEach { recorder.streamEvents(id) { listOf(it) } }
        recorder.complete(id, TaskCompletion())
    }

    private fun message(
        direction: StreamDirection,
        text: String,
    ): WebSocketMessage = WebSocketMessage(
        type = WebSocketFrameType.TEXT,
        direction = direction,
        payload = text.encodeToByteArray(),
    )
}
