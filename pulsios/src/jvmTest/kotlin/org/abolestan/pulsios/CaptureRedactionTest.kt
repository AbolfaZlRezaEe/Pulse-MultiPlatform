package org.abolestan.pulsios

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.capture.LogRecord
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.OkHttpRecorder
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.model.stream.StreamProtocol
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.platform.DesktopInspectorPlatform
import org.abolestan.pulsios.redaction.RedactionRules
import org.abolestan.pulsios.redaction.Redactor
import org.abolestan.pulsios.store.InspectorStore
import org.abolestan.pulsios.stream.StreamEvent
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.zip.DeflaterOutputStream
import java.util.zip.GZIPOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CaptureRedactionTest {
    private val directory: File = Files.createTempDirectory("inspector_capture").toFile()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/api/auth/login") { exchange ->
            val response = """{"access_token":"server-secret","name":"Alex"}""".encodeToByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.responseHeaders.add("Set-Cookie", "session=cookie-secret")
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        start()
    }

    @AfterTest
    fun tearDown() {
        server.stop(0)
        directory.deleteRecursively()
    }

    @Test
    fun `custom rules outcome should apply to logs crashes and streams`(): Unit = runBlocking {
        val platform = DesktopInspectorPlatform(directory)
        val store = InspectorStore(
            fileSystem = FileSystem.SYSTEM,
            rootDirectory = directory.toOkioPath(),
            sessionLock = platform.sessionLock,
            session = platform.session("rules", System.currentTimeMillis()),
            dispatcher = Dispatchers.IO.limitedParallelism(1),
        )
        val redactor = Redactor()
        redactor.rules = RedactionRules(
            fields = setOf("iban"),
            patterns = listOf(Regex("ORD-\\d+")),
        )
        val recorder = NetworkRecorder(
            store = store,
            redactor = redactor,
        )

        recorder.log(
            LogRecord(
                level = LogLevel.ERROR,
                label = "Test",
                text = "failed ORD-111",
                metadata = mapOf("iban" to "IR222"),
            ),
        )
        recorder.log(
            LogRecord(
                level = LogLevel.CRITICAL,
                label = "Crash",
                text = "boom",
                throwable = IllegalStateException("ORD-333"),
            ),
        )
        val id = recorder.start(
            RequestRecord(
                url = "https://a.b/socket?iban=IR444",
                method = "GET",
            ),
        )
        recorder.openStream(
            id = id,
            protocol = StreamProtocol.SOCKET_IO,
        )
        recorder.streamEvents(id) {
            listOf(
                StreamEvent(
                    kind = StreamEventKind.MESSAGE,
                    direction = StreamDirection.RECEIVED,
                    name = "ORD-555",
                    payload = """{"iban":"IR666"}""".encodeToByteArray(),
                ),
            )
        }
        recorder.complete(id, TaskCompletion())
        store.awaitIdle()

        val stored = directory.walk().filter { it.isFile }.joinToString("\n") { it.readText() }
        assertContains(stored, "failed <private>")
        listOf("ORD-111", "IR222", "ORD-333", "IR444", "ORD-555", "IR666").forEach {
            assertFalse(it in stored, it)
        }
    }

    @Test
    fun `captured call outcome should be stored redacted with timing`(): Unit = runBlocking {
        val platform = DesktopInspectorPlatform(directory)
        val store = InspectorStore(
            fileSystem = FileSystem.SYSTEM,
            rootDirectory = directory.toOkioPath(),
            sessionLock = platform.sessionLock,
            session = platform.session("capture", System.currentTimeMillis()),
            dispatcher = Dispatchers.IO.limitedParallelism(1),
        )
        val interceptor = OkHttpRecorder { NetworkRecorder(store) }
        val client = OkHttpClient.Builder()
            .addInterceptor(interceptor)
            .eventListenerFactory(interceptor)
            .build()
        val request = Request.Builder()
            .url("http://127.0.0.1:${server.address.port}/api/auth/login?token=query-secret&page=1")
            .header("Authorization", "Bearer header-secret")
            .header("Cookie", "id=cookie-secret")
            .post(
                """{"phone":"5550100000","otp":"999111","name":"visible"}"""
                    .toRequestBody("application/json".toMediaType()),
            )
            .build()

        val received = client.newCall(request).execute().use { it.body.string() }
        store.awaitIdle()

        assertContains(received, "server-secret")
        val task = store.snapshot.value.tasks.single()
        assertEquals(TaskState.SUCCESS, task.state)
        assertContains(task.url, "page=1")
        assertNotNull(task.metrics?.transactions?.single()?.timing?.responseEnd)
        val stored = directory.walk().filter { it.isFile }.joinToString("\n") { runCatching { it.readText() }.getOrDefault("") }
        assertContains(stored, "visible")
        assertContains(stored, "<private>")
        listOf("query-secret", "header-secret", "cookie-secret", "server-secret", "5550100000", "999111").forEach {
            assertFalse(it in stored, it)
        }
    }

    @Test
    fun `encoded body outcome should be stored decoded and redacted or not at all`(): Unit = runBlocking {
        val platform = DesktopInspectorPlatform(directory)
        val store = InspectorStore(
            fileSystem = FileSystem.SYSTEM,
            rootDirectory = directory.toOkioPath(),
            sessionLock = platform.sessionLock,
            session = platform.session("encoded", System.currentTimeMillis()),
            dispatcher = Dispatchers.IO.limitedParallelism(1),
        )
        val recorder = NetworkRecorder(store)
        val json = """{"token":"gzip-secret","name":"visible"}""".encodeToByteArray()
        val gzip = ByteArrayOutputStream().use { output ->
            GZIPOutputStream(output).use { it.write(json) }
            output.toByteArray()
        }
        val deflate = ByteArrayOutputStream().use { output ->
            DeflaterOutputStream(output).use { it.write(json) }
            output.toByteArray()
        }
        val plain = """{"token":"plain-secret","name":"shown"}""".encodeToByteArray()

        fun captureResponse(
            url: String,
            encoding: String,
            body: ByteArray,
        ) {
            val id = recorder.start(RequestRecord(url = url, method = "GET"))
            recorder.complete(
                id,
                TaskCompletion(
                    response = ResponseRecord(
                        statusCode = 200,
                        headers = mapOf("Content-Type" to "application/json", "Content-Encoding" to encoding),
                    ),
                    responseBody = body,
                ),
            )
        }
        captureResponse("https://a.b/gzip", "gzip", gzip)
        captureResponse("https://a.b/deflate", "deflate", deflate)
        captureResponse("https://a.b/br", "br", plain)
        store.awaitIdle()

        val tasks = store.snapshot.value.tasks.associateBy { it.url }
        val gzipTask = tasks.getValue("https://a.b/gzip")
        val deflateTask = tasks.getValue("https://a.b/deflate")
        val brTask = tasks.getValue("https://a.b/br")
        val gzipBody = store.readBody(gzipTask.sessionId, gzipTask.responseBody?.fileName)?.decodeToString().orEmpty()
        val brBody = store.readBody(brTask.sessionId, brTask.responseBody?.fileName)?.decodeToString().orEmpty()
        assertContains(gzipBody, "visible")
        assertFalse("gzip-secret" in gzipBody)
        assertNull(deflateTask.responseBody)
        assertContains(brBody, "shown")
        assertFalse("plain-secret" in brBody)
    }
}
