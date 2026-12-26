package org.abolestan.pulse.stream

import org.abolestan.pulse.capture.NetworkRecorder
import org.abolestan.pulse.model.ResponseRecord
import org.abolestan.pulse.model.stream.StreamProtocol

class EventStreamCapture(
    private val recorder: NetworkRecorder,
    private val id: String,
    response: ResponseRecord,
) {
    companion object {
        private const val CONTENT_TYPE = "text/event-stream"

        fun isEventStream(contentType: String?): Boolean =
            contentType.orEmpty().trimStart().startsWith(CONTENT_TYPE, ignoreCase = true)
    }

    private val decoder = ServerSentEventDecoder(recorder.streamPayloadLimit)

    init {
        recorder.openStream(
            id = id,
            protocol = StreamProtocol.SERVER_SENT_EVENTS,
            response = response,
        )
    }

    fun receive(bytes: ByteArray) = recorder.streamEvents(id) { decoder.feed(bytes) }

    fun receive(read: () -> ByteArray) = recorder.streamEvents(id) { decoder.feed(read()) }

    fun finish() = recorder.streamEvents(id) { decoder.finish() }
}
