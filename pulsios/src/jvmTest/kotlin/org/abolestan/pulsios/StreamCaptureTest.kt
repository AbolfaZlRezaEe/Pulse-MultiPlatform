package org.abolestan.pulsios

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.OkHttpRecorder
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.model.stream.StreamProtocol
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.sample.SampleInspector
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.io.encoding.Base64
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class StreamCaptureTest {
    private val directory = Files.createTempDirectory("inspector_streams").toFile()
    private val store = SampleInspector.emptyController(directory).store
    private val recorder = OkHttpRecorder { NetworkRecorder(store) }
    private val client = OkHttpClient.Builder()
        .addInterceptor(recorder)
        .eventListenerFactory(recorder)
        .build()

    @AfterTest
    fun tearDown() {
        client.dispatcher.executorService.shutdownNow()
        directory.deleteRecursively()
    }

    private fun task(): NetworkTaskRecord = runBlocking {
        store.awaitIdle()
        store.snapshot.value.tasks.single()
    }

    private fun awaitTask(condition: (NetworkTaskRecord) -> Boolean): NetworkTaskRecord = runBlocking {
        withTimeout(10_000) {
            while (true) {
                store.awaitIdle()
                store.snapshot.value.tasks.singleOrNull()?.takeIf(condition)?.let { return@withTimeout it }
                delay(20)
            }
            error("unreachable")
        }
    }

    private fun events(): List<StreamEventRecord> = runBlocking { store.streamEvents(task()) }

    private fun open(
        server: WebSocketTestServer,
        path: String = "/live",
        onOpen: (WebSocket) -> Unit = {},
    ): CountDownLatch {
        val done = CountDownLatch(1)
        client.newWebSocket(
            Request.Builder().url("ws://127.0.0.1:${server.port}$path").build(),
            object : WebSocketListener() {
                override fun onOpen(
                    webSocket: WebSocket,
                    response: Response,
                ) = onOpen(webSocket)

                override fun onMessage(
                    webSocket: WebSocket,
                    bytes: ByteString,
                ) = Unit

                override fun onClosing(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String,
                ) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(
                    webSocket: WebSocket,
                    code: Int,
                    reason: String,
                ) = done.countDown()

                override fun onFailure(
                    webSocket: WebSocket,
                    t: Throwable,
                    response: Response?,
                ) = done.countDown()
            },
        )
        return done
    }

    @Test
    fun `event stream outcome should be recorded while the response is open`() {
        val release = CountDownLatch(1)
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.responseHeaders.add("Content-Type", "text/event-stream; charset=utf-8")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { body ->
                body.write("id: 7\nevent: chunk\ndata: {\"chunk\":\"سلام\",\"token\":\"abc\"}\n\n".encodeToByteArray())
                body.flush()
                release.await(10, TimeUnit.SECONDS)
                body.write("event: done\ndata: 1\ndata: 2\n\n".encodeToByteArray())
            }
        }
        server.start()
        try {
            client.newCall(Request.Builder().url("http://127.0.0.1:${server.address.port}/").build()).execute().use {
                assertEquals("id: 7", it.body.source().readUtf8Line())
                val live = awaitTask { task -> task.stream?.eventCount == 1L }
                assertEquals(TaskState.PENDING, live.state)
                assertEquals(200, live.statusCode)
                val event = events().single()
                assertEquals("chunk", event.name)
                assertEquals("{\"chunk\":\"سلام\",\"token\":\"<private>\"}", event.text)
                assertEquals("7", event.attributes[StreamAttribute.ID])
                release.countDown()
                it.body.string()
            }
        } finally {
            server.stop(0)
        }

        val finished = awaitTask { it.state == TaskState.SUCCESS }
        assertEquals(StreamProtocol.SERVER_SENT_EVENTS, finished.stream?.protocol)
        assertEquals(listOf("chunk", "done"), events().map { it.name })
        assertEquals("1\n2", events().last().text)
        assertNotNull(finished.responseBody)
    }

    @Test
    fun `web socket outcome should record both directions and control frames`() = checkWebSocket(false)

    @Test
    fun `compressed web socket outcome should record inflated messages`() = checkWebSocket(true)

    private fun checkWebSocket(isCompressing: Boolean) {
        val long = "x".repeat(70_000)
        val server = WebSocketTestServer(isCompressing) {
            repeat(3) { skipFrame() }
            send(1, "{\"password\":\"hunter2\",\"n\":1}".encodeToByteArray())
            send(1, "{\"password\":\"hunter2\",\"n\":2}".encodeToByteArray())
            send(1, long.encodeToByteArray())
            send(1, "frag".encodeToByteArray(), isFinal = false)
            send(9, "hi".encodeToByteArray())
            send(1, "ment".encodeToByteArray(), isFirst = false)
            send(2, byteArrayOf(0, 1, -1))
            send(8, byteArrayOf(3, -24) + "bye".encodeToByteArray())
            while (skipFrame() != 8) Unit
        }
        server.use {
            val done = open(server) { socket ->
                socket.send("hello ".repeat(400))
                socket.send("hello ".repeat(400))
                socket.send(byteArrayOf(0, 9).toByteString())
            }
            assertTrue(done.await(10, TimeUnit.SECONDS))
        }

        val task = awaitTask { it.state != TaskState.PENDING && it.stream?.eventCount == 13L }
        val events = events()
        assertEquals(TaskType.WEB_SOCKET, task.taskType)
        assertTrue(task.url.startsWith("ws://"))
        assertEquals(TaskState.SUCCESS, task.state)
        assertEquals(101, task.statusCode)
        assertEquals(StreamEventKind.OPEN, events.first().kind)
        val sent = events.filter { it.direction == StreamDirection.SENT && it.kind == StreamEventKind.MESSAGE }
        assertEquals(listOf("hello ".repeat(400), "hello ".repeat(400), ""), sent.map { it.text })
        assertContentEquals(byteArrayOf(0, 9), Base64.decode(sent.last().binary!!))
        val received = events.filter { it.direction == StreamDirection.RECEIVED && it.kind == StreamEventKind.MESSAGE }
        assertEquals(
            listOf("{\"password\":\"<private>\",\"n\":1}", "{\"password\":\"<private>\",\"n\":2}", long, "fragment", ""),
            received.map { it.text },
        )
        assertEquals(70_000, received[2].size)
        assertEquals("hi", events.single { it.kind == StreamEventKind.PING }.text)
        assertEquals("hi", events.single { it.kind == StreamEventKind.PONG }.text)
        val close = events.first { it.kind == StreamEventKind.CLOSE }
        assertEquals("1000", close.attributes[StreamAttribute.CLOSE_CODE])
        assertEquals("bye", close.attributes[StreamAttribute.REASON])
    }

    @Test
    fun `socket io outcome should be decoded from web socket frames`() {
        val server = WebSocketTestServer(false) {
            send(1, "0{\"sid\":\"a\"}".encodeToByteArray())
            repeat(2) { skipFrame() }
            send(1, "431[\"ok\"]".encodeToByteArray())
            send(1, "451-/room,[\"file\",{\"_placeholder\":true,\"num\":0}]".encodeToByteArray())
            send(2, byteArrayOf(0, 5))
            send(8, byteArrayOf(3, -24))
            while (skipFrame() != 8) Unit
        }
        server.use {
            val done = open(server, "/socket.io/?EIO=4&transport=websocket") { socket ->
                socket.send("40{\"token\":\"abc\"}")
                socket.send("421[\"join\",\"general\",2]")
            }
            assertTrue(done.await(10, TimeUnit.SECONDS))
        }

        val task = awaitTask { it.state == TaskState.SUCCESS && it.stream?.eventCount == 9L }
        val events = events()
        assertEquals(StreamProtocol.SOCKET_IO, task.stream?.protocol)
        assertEquals("{\"token\":\"<private>\"}", events.single { it.kind == StreamEventKind.CONNECT }.text)
        val join = events.first { it.name == "join" }
        assertEquals("[\"general\",2]", join.text)
        assertEquals("/", join.attributes[StreamAttribute.NAMESPACE])
        val ack = events.single { it.kind == StreamEventKind.ACKNOWLEDGEMENT }
        assertEquals("join", ack.name)
        assertEquals("1", ack.attributes[StreamAttribute.ACKNOWLEDGEMENT_ID])
        val file = events.filter { it.name == "file" }
        assertEquals(listOf(StreamEventKind.EVENT, StreamEventKind.ATTACHMENT), file.map { it.kind })
        assertEquals("/room", file.first().attributes[StreamAttribute.NAMESPACE])
    }

    @Test
    fun `dropped connection outcome should fail the task`() {
        val server = WebSocketTestServer(false) { send(1, "one".encodeToByteArray()) }
        server.use { assertTrue(open(server).await(10, TimeUnit.SECONDS)) }

        val task = awaitTask { it.state != TaskState.PENDING }
        assertEquals(TaskState.FAILURE, task.state)
        assertNotNull(task.error)
        assertTrue(events().any { it.text == "one" })
        assertFalse(events().any { it.kind == StreamEventKind.CLOSE })
    }
}
