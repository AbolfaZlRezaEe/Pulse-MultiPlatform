package org.abolestan.pulsios.store

import okio.Path
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.model.stream.StreamSummary
import org.abolestan.pulsios.model.TaskState

internal class SessionLoader(
    private val files: StoreFiles,
    private val sessionLock: SessionLock,
    private val storedStreamEvents: (NetworkTaskRecord) -> List<StreamEventRecord>,
) {
    fun load(
        directories: List<Path>,
        liveSessionId: String? = null,
    ): LoadedSessions {
        val sessions = mutableListOf<SessionRecord>()
        val tasks = LinkedHashMap<String, NetworkTaskRecord>()
        val messages = LinkedHashMap<String, LogMessageRecord>()
        val openStreams = mutableSetOf<String>()
        directories.forEach { directory ->
            val record = files.readSession(directory) ?: return@forEach
            val isLive = record.id == liveSessionId || sessionLock.isHeldElsewhere(directory / StoreFiles.LOCK_FILE)
            if (files.isEmptySession(directory)) return@forEach
            sessions += record
            files.readJournal(directory / StoreFiles.TASKS_JOURNAL, NetworkTaskRecord.serializer()) {
                tasks[it.id] = if (isLive) it else it.interrupted()
                if (it.stream != null && it.state == TaskState.PENDING) openStreams += it.id else openStreams -= it.id
            }
            files.readJournal(directory / StoreFiles.MESSAGES_JOURNAL, LogMessageRecord.serializer()) {
                messages[it.id] = it
            }
        }
        openStreams.forEach { id ->
            tasks[id]?.let { tasks[id] = it.copy(stream = storedSummary(it)) }
        }
        return LoadedSessions(
            sessions = sessions,
            tasks = tasks.values.sortedBy { it.createdAt },
            messages = messages.values.sortedBy { it.createdAt },
        )
    }

    private fun storedSummary(task: NetworkTaskRecord): StreamSummary? {
        val events = storedStreamEvents(task)
        val protocol = task.stream?.protocol ?: return null
        val summary = events.fold(StreamSummary(protocol), StreamSummary::adding)
        val count = events.lastOrNull()?.let { it.index + 1 } ?: 0
        return summary.copy(eventCount = count, droppedCount = count - events.size)
    }
}
