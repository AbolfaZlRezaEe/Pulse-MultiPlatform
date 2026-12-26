package org.abolestan.pulse.ktor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.abolestan.pulse.Pulse
import org.abolestan.pulse.model.NetworkTaskRecord
import org.abolestan.pulse.model.TaskState

object RecordedTasks {
    private const val TIMEOUT = 10_000L
    private const val INTERVAL = 50L
    private const val SETTLE = 400L

    suspend fun finished(
        marker: String,
        count: Int = 1,
    ): List<NetworkTaskRecord> = withContext(Dispatchers.Default) {
        withTimeout(TIMEOUT) {
            while (matching(marker).count { it.state != TaskState.PENDING } < count) delay(INTERVAL)
            delay(SETTLE)
            matching(marker)
        }
    }

    suspend fun body(
        task: NetworkTaskRecord,
        isRequest: Boolean = false,
    ): String {
        Pulse.store.awaitIdle()
        val record = if (isRequest) task.requestBody else task.responseBody
        return Pulse.store.readBody(task.sessionId, record?.fileName)?.decodeToString().orEmpty()
    }

    private suspend fun matching(marker: String): List<NetworkTaskRecord> {
        Pulse.store.awaitIdle()
        return Pulse.store.snapshot.value.tasks.filter { marker in it.url }
    }
}
