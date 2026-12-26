package org.abolestan.pulsios.recording

import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.model.stream.StreamProtocol
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.stream.StreamEvent

internal class StreamRecording(
    private val recorder: NetworkRecorder,
    url: String,
    method: String,
    headers: Map<String, String>,
    protocol: StreamProtocol,
    taskType: TaskType,
) {
    private val id = recorder.start(
        request = RequestRecord(
            url = url,
            method = method,
            headers = headers,
        ),
        taskType = taskType,
    )

    init {
        recorder.openStream(id, protocol)
    }

    fun record(event: StreamEvent) = recorder.streamEvents(id) { listOf(event) }

    fun close() = recorder.complete(id, TaskCompletion())

    fun fail(error: Throwable) {
        val description = error.toString()
        record(
            StreamEvent(
                kind = StreamEventKind.ERROR,
                direction = StreamDirection.LOCAL,
                payload = description.encodeToByteArray(),
            ),
        )
        recorder.complete(
            id,
            TaskCompletion(
                error = ErrorRecord(
                    domain = error::class.simpleName.orEmpty(),
                    code = -1,
                    description = description,
                    shortDescription = error.message ?: description,
                ),
            ),
        )
    }
}
