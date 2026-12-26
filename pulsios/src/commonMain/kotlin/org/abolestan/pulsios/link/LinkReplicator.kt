package org.abolestan.pulsios.link

import org.abolestan.pulsios.model.BodyRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.store.InspectorStore
import kotlin.io.encoding.Base64

internal class LinkReplicator(
    private val store: InspectorStore,
    private val channel: SecureChannel,
    have: ViewerMessage.Have,
) {
    private companion object {
        const val EVENT_BATCH = 200
        const val EVENT_BATCH_SIZE = 1_048_576L
    }

    private val knownTasks = have.taskIds.toHashSet()
    private val sentMessages = have.messageIds.toHashSet()
    private val sentTasks = HashMap<String, NetworkTaskRecord>()
    private val sentBodies = HashSet<String>()
    private val sentEvents = HashMap<String, Long>()

    suspend fun run() {
        store.snapshot.collect { snapshot ->
            snapshot.messages
                .filter { it.sessionId == snapshot.currentSessionId && it.id !in sentMessages }
                .forEach {
                    channel.send(ViewerMessage.Message(it))
                    sentMessages += it.id
                }
            snapshot.tasks
                .filter { it.sessionId == snapshot.currentSessionId }
                .forEach { send(it) }
        }
    }

    private suspend fun send(task: NetworkTaskRecord) {
        if (knownTasks.remove(task.id)) sentTasks[task.id] = task
        if (sentTasks[task.id] == task) return
        task.requestBody?.let { send(task, it) }
        task.responseBody?.let { send(task, it) }
        sendEvents(task)
        channel.send(ViewerMessage.Task(task))
        sentTasks[task.id] = task
    }

    private suspend fun send(
        task: NetworkTaskRecord,
        body: BodyRecord,
    ) {
        if (body.fileName in sentBodies || body.size > ViewerProtocol.BODY_LIMIT) return
        val data = store.readBody(task.sessionId, body.fileName) ?: return
        channel.send(ViewerMessage.Body(body.fileName, Base64.encode(data)))
        sentBodies += body.fileName
    }

    private suspend fun sendEvents(task: NetworkTaskRecord) {
        val count = task.stream?.eventCount ?: return
        val next = sentEvents[task.id] ?: 0
        if (count <= next) return
        val pending = store.streamEvents(task).filter { it.index >= next }
        var start = 0
        while (start < pending.size) {
            var end = start
            var size = 0L
            while (end < pending.size && end - start < EVENT_BATCH && size < EVENT_BATCH_SIZE) {
                size += pending[end].text.length + (pending[end].binary?.length ?: 0)
                end++
            }
            channel.send(ViewerMessage.Events(task.id, pending.subList(start, end)))
            start = end
        }
        pending.lastOrNull()?.let { sentEvents[task.id] = it.index + 1 }
    }
}
