package org.abolestan.pulse

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulse.capture.NetworkRecorder
import org.abolestan.pulse.capture.OkHttpRecorder
import org.abolestan.pulse.model.TaskState
import org.abolestan.pulse.platform.DesktopInspectorPlatform
import org.abolestan.pulse.store.InspectorStore
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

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
}
