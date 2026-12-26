package org.abolestan.pulse.ktor

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import org.abolestan.pulse.Pulse
import org.abolestan.pulse.model.TaskState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid

class MockCaptureTest {
    init {
        Pulse.start()
    }

    @Test
    fun oneShotChannelBodyOutcomeShouldReachEngineAndBeRecorded() = runBlocking<Unit> {
        val marker = Uuid.random().toString()
        var received = ""
        val engine = MockEngine { request ->
            received = request.body.toByteArray().decodeToString()
            respond("done")
        }
        val client = HttpClient(engine) { install(PulseKtor) }

        val response = client.post("https://example.test/upload?id=$marker") {
            setBody(ByteReadChannel("one shot"))
        }.bodyAsText()

        assertEquals("done", response)
        assertEquals("one shot", received)
        val task = RecordedTasks.finished(marker).single()
        assertEquals(TaskState.SUCCESS, task.state)
        assertEquals("one shot", RecordedTasks.body(task, isRequest = true))
        assertEquals("done", RecordedTasks.body(task))
    }
}
