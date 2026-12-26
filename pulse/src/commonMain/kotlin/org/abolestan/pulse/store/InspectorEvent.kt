package org.abolestan.pulse.store

import org.abolestan.pulse.model.LogMessageRecord
import org.abolestan.pulse.model.NetworkTaskRecord

sealed interface InspectorEvent {
    data class MessageStored(val message: LogMessageRecord) : InspectorEvent

    data class TaskCreated(val task: NetworkTaskRecord) : InspectorEvent

    data class TaskProgress(val task: NetworkTaskRecord) : InspectorEvent

    data class TaskCompleted(val task: NetworkTaskRecord) : InspectorEvent
}
