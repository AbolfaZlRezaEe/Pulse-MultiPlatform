package org.abolestan.pulsios.ktor

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.plugins.sse.sse
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.OutgoingContent
import io.ktor.http.contentType
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.readLine
import io.ktor.utils.io.writeStringUtf8
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.abolestan.pulsios.Pulsios
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.model.stream.StreamEventKind
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.uuid.Uuid

abstract class EngineCaptureTest {
    private val server = TestServer()

    open val recordsConnection: Boolean = false

    init {
        Pulsios.start()
    }

    abstract fun client(configure: HttpClientConfig<*>.() -> Unit): HttpClient

    private fun inspected(configure: HttpClientConfig<*>.() -> Unit = {}): HttpClient = client {
        install(PulsiosKtor)
        configure()
    }

    @AfterTest
    fun tearDown() = server.stop()

    private fun marker(): String = "id=" + Uuid.random().toString()

    @Test
    fun postOutcomeShouldBeRecordedOnceAndRedacted() = runBlocking<Unit> {
        val marker = marker()
        val received = inspected().post("${server.url}/echo?$marker") {
            header("Authorization", "Bearer header-secret")
            contentType(ContentType.Application.Json)
            setBody("""{"password":"body-secret","name":"visible"}""")
        }.bodyAsText()

        assertContains(received, "server-secret")
        val task = RecordedTasks.finished(marker).single()
        assertEquals(TaskState.SUCCESS, task.state)
        assertEquals(200, task.statusCode)
        val stored = task.toString() + RecordedTasks.body(task) + RecordedTasks.body(task, isRequest = true)
        assertContains(stored, "visible")
        listOf("header-secret", "body-secret", "server-secret", "cookie-secret").forEach {
            assertFalse(it in stored, it)
        }
        assertNotNull(task.metrics?.transactions?.single()?.timing?.responseEnd)
        assertEquals(recordsConnection, task.metrics?.transactions?.single()?.remoteAddress != null)
    }

    @Test
    fun streamedRequestBodyOutcomeShouldBeWrittenOnceAndRecorded() = runBlocking<Unit> {
        val marker = marker()
        var writes = 0
        val received = inspected().post("${server.url}/echo?$marker") {
            setBody(
                object : OutgoingContent.WriteChannelContent() {
                    override val contentType: ContentType = ContentType.Application.Json

                    override suspend fun writeTo(channel: ByteWriteChannel) {
                        writes++
                        channel.writeStringUtf8("""{"name":""")
                        channel.flush()
                        channel.writeStringUtf8(""""streamed"}""")
                    }
                },
            )
        }.bodyAsText()

        assertContains(received, "streamed")
        assertEquals(1, writes)
        val task = RecordedTasks.finished(marker).single()
        assertContains(RecordedTasks.body(task, isRequest = true), "streamed")
    }

    @Test
    fun largeResponseOutcomeShouldReachCallerWithoutStoredBody() = runBlocking<Unit> {
        val marker = marker()
        val received = inspected().get("${server.url}/large?$marker").bodyAsText()

        assertEquals(10_000_000, received.length)
        val task = RecordedTasks.finished(marker).single()
        assertEquals(10_000_000, task.responseBodySize)
        assertNull(task.responseBody)
    }

    @Test
    fun eventStreamOutcomeShouldArriveWhileOpenAndRecordEvents() = runBlocking<Unit> {
        val marker = marker()
        withTimeout(10_000) {
            inspected().prepareGet("${server.url}/events?$marker").execute { response ->
                val channel: ByteReadChannel = response.bodyAsChannel()
                assertEquals("data: event0", channel.readLine())
                while (channel.readLine() != null) Unit
            }
        }

        val task = RecordedTasks.finished(marker).single()
        val events = Pulsios.store.streamEvents(task).filter { it.kind == StreamEventKind.MESSAGE }
        assertEquals(listOf("event0", "event1", "event2"), events.map { it.text })
    }

    @Test
    fun abandonedEventStreamOutcomeShouldNotHang() = runBlocking<Unit> {
        val marker = marker()
        withTimeout(10_000) {
            inspected().prepareGet("${server.url}/events?$marker").execute { response ->
                assertEquals("data: event0", response.bodyAsChannel().readLine())
            }
        }

        assertEquals(1, RecordedTasks.finished(marker).size)
    }

    @Test
    fun encodedUrlOutcomeShouldBeRecordedOnce() = runBlocking<Unit> {
        val marker = marker()
        inspected().get("${server.url}/hello?$marker&q=a%20b+c&x=%D8%A7&y={1}|2").bodyAsText()

        assertEquals(1, RecordedTasks.finished(marker).size)
    }

    @Test
    fun redirectOutcomeShouldRecordEveryHopOnce() = runBlocking<Unit> {
        val marker = marker()
        assertEquals("hello world", inspected().get("${server.url}/redirect?$marker").bodyAsText())

        val tasks = RecordedTasks.finished(marker.substringAfter('='), count = 2)
        assertEquals(listOf(200, 302), tasks.map { it.statusCode }.sorted())
        assertEquals(listOf(TaskState.SUCCESS, TaskState.SUCCESS), tasks.map { it.state })
        tasks.forEach { assertNull(it.error) }
    }

    @Test
    fun retriedCallOutcomeShouldRecordEveryAttempt() = runBlocking<Unit> {
        val marker = marker()
        val client = inspected {
            install(HttpRequestRetry) {
                retryOnServerErrors(maxRetries = 2)
                delayMillis { 10 }
            }
        }

        assertEquals("recovered", client.get("${server.url}/flaky?$marker").bodyAsText())

        val tasks = RecordedTasks.finished(marker, count = 2)
        assertEquals(listOf(200, 503), tasks.map { it.statusCode }.sorted())
        tasks.forEach { assertNull(it.error) }
    }

    @Test
    fun errorStatusOutcomeShouldBeFailure() = runBlocking<Unit> {
        val marker = marker()
        inspected().get("${server.url}/missing?$marker").bodyAsText()

        assertEquals(TaskState.FAILURE, RecordedTasks.finished(marker).single().state)
    }

    @Test
    fun unreachableHostOutcomeShouldRecordError() = runBlocking<Unit> {
        val marker = marker()
        assertFailsWith<Exception> { inspected().get("http://127.0.0.1:1/?$marker") }

        val task = RecordedTasks.finished(marker).single()
        assertEquals(TaskState.FAILURE, task.state)
        assertNotNull(task.error)
    }

    @Test
    fun cancellationOutcomeShouldRecordError() = runBlocking<Unit> {
        val marker = marker()
        val client = inspected()
        val call = async { client.get("${server.url}/slow?$marker") }
        delay(1_000)
        call.cancelAndJoin()

        val task = RecordedTasks.finished(marker).single()
        assertEquals(TaskState.FAILURE, task.state)
        assertNotNull(task.error)
    }

    @Test
    fun compressedResponseOutcomeShouldBeStoredDecoded() = runBlocking<Unit> {
        val marker = marker()
        val client = inspected { install(ContentEncoding) { gzip() } }

        assertEquals("compressed text", client.get("${server.url}/gzip?$marker").bodyAsText())
        val task = RecordedTasks.finished(marker).single()
        assertEquals("compressed text", RecordedTasks.body(task))
    }

    @Test
    fun sseSessionOutcomeShouldRecordEventsOnce() = runBlocking<Unit> {
        val marker = marker()
        val client = inspected { install(SSE) }
        val received = mutableListOf<String>()
        withTimeout(10_000) {
            client.sse("${server.url}/events?$marker") {
                incoming.collect { received += it.data.orEmpty() }
            }
        }

        assertEquals(listOf("event0", "event1", "event2"), received)
        val task = RecordedTasks.finished(marker).single()
        val events = Pulsios.store.streamEvents(task).filter { it.kind == StreamEventKind.MESSAGE }
        assertEquals(listOf("event0", "event1", "event2"), events.map { it.text })
    }

    @Test
    fun webSocketOutcomeShouldRecordFramesOnce() = runBlocking<Unit> {
        val marker = marker()
        val client = inspected { install(WebSockets) }
        withTimeout(10_000) {
            client.webSocket(server.url.replace("http", "ws") + "/socket?$marker") {
                send(Frame.Text("ping"))
                assertEquals("echo ping", (incoming.receive() as Frame.Text).readText())
                close()
            }
        }

        val task = RecordedTasks.finished(marker).single()
        val messages = Pulsios.store.streamEvents(task).filter { it.kind == StreamEventKind.MESSAGE }
        assertEquals(listOf("ping", "echo ping"), messages.map { it.text })
    }
}
