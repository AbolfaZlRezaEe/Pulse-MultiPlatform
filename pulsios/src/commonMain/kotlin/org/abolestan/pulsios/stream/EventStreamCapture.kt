package org.abolestan.pulsios.stream

import org.abolestan.pulsios.InternalPulsiosApi
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.stream.StreamProtocol

/** Used by the integrations to record a server sent events response. */
@InternalPulsiosApi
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
