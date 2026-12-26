package org.abolestan.pulsios.model

import androidx.compose.runtime.Immutable

/** One row of the console: a request or a log message. */
@Immutable
internal sealed interface InspectorEntry {
    val id: String
    val sessionId: String
    val createdAt: Long
    val isPinned: Boolean

    data class Task(val task: NetworkTaskRecord) : InspectorEntry {
        override val id: String get() = task.id
        override val sessionId: String get() = task.sessionId
        override val createdAt: Long get() = task.createdAt
        override val isPinned: Boolean get() = task.isPinned
    }

    data class Message(val message: LogMessageRecord) : InspectorEntry {
        override val id: String get() = message.id
        override val sessionId: String get() = message.sessionId
        override val createdAt: Long get() = message.createdAt
        override val isPinned: Boolean get() = message.isPinned
    }
}
