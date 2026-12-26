package org.abolestan.pulsios.ktor

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.abolestan.pulsios.Pulsios
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.TaskState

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
        Pulsios.store.awaitIdle()
        val record = if (isRequest) task.requestBody else task.responseBody
        return Pulsios.store.readBody(task.sessionId, record?.fileName)?.decodeToString().orEmpty()
    }

    private suspend fun matching(marker: String): List<NetworkTaskRecord> {
        Pulsios.store.awaitIdle()
        return Pulsios.store.snapshot.value.tasks.filter { marker in it.url }
    }
}
