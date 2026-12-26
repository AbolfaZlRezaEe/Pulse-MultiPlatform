package org.abolestan.pulsios.archive

import kotlinx.serialization.Serializable
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.model.stream.StreamSummary

@Serializable
internal data class StreamArchive(
    val summary: StreamSummary,
    val events: List<StreamEventRecord>,
    val isTranscriptBody: Boolean,
) {
    companion object {
        private const val KEY_PREFIX = "pulse.stream."

        fun key(taskId: String): String = KEY_PREFIX + taskId
    }
}
