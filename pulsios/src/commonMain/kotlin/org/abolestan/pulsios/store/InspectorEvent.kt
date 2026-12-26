package org.abolestan.pulsios.store

import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord

/** A change in the store. */
internal sealed interface InspectorEvent {
    data class MessageStored(val message: LogMessageRecord) : InspectorEvent

    data class TaskCreated(val task: NetworkTaskRecord) : InspectorEvent

    data class TaskProgress(val task: NetworkTaskRecord) : InspectorEvent

    data class TaskCompleted(val task: NetworkTaskRecord) : InspectorEvent
}
