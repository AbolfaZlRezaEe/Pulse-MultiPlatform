package org.abolestan.pulsios

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.OkHttpRecorder
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.platform.DesktopInspectorPlatform
import org.abolestan.pulsios.store.InspectorStore
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.zip.GZIPOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TransferSizeTest {
    private companion object {
        const val EVENT = "data: hello\n\n"
        const val REQUEST_BODY = """{"name":"visible"}"""
    }

    private val directory: File = Files.createTempDirectory("inspector_transfer").toFile()
    private val platform = DesktopInspectorPlatform(directory)
    private val store = InspectorStore(
        fileSystem = FileSystem.SYSTEM,
        rootDirectory = directory.toOkioPath(),
        sessionLock = platform.sessionLock,
        session = platform.session("transfer", System.currentTimeMillis()),
        dispatcher = Dispatchers.IO.limitedParallelism(1),
    )
    private val interceptor = OkHttpRecorder { NetworkRecorder(store) }
    private val client = OkHttpClient.Builder()
        .addInterceptor(interceptor)
        .eventListenerFactory(interceptor)
        .build()
    private val testFinished = CountDownLatch(1)
    private val executor = Executors.newCachedThreadPool()
    private val text = "x".repeat(10_000)
    private val compressed = ByteArrayOutputStream()
        .also { output -> GZIPOutputStream(output).use { it.write(text.encodeToByteArray()) } }
        .toByteArray()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        executor = this@TransferSizeTest.executor
        createContext("/gzip") { exchange ->
            exchange.responseHeaders.add("Content-Encoding", "gzip")
            exchange.sendResponseHeaders(200, compressed.size.toLong())
            exchange.responseBody.use { it.write(compressed) }
        }
        createContext("/stream") { exchange ->
            sendEvent(exchange)
            exchange.close()
        }
        createContext("/endless") { exchange ->
            sendEvent(exchange)
            testFinished.await()
            exchange.close()
        }
        start()
    }

    @AfterTest
    fun tearDown() {
        testFinished.countDown()
        server.stop(0)
        executor.shutdownNow()
        directory.deleteRecursively()
    }

    private fun sendEvent(exchange: HttpExchange) {
        exchange.requestBody.readBytes()
        exchange.responseHeaders.add("Content-Type", "text/event-stream")
        exchange.sendResponseHeaders(200, 0)
        exchange.responseBody.write(EVENT.encodeToByteArray())
        exchange.responseBody.flush()
    }

    private fun request(path: String): Request = Request.Builder()
        .url("http://127.0.0.1:${server.address.port}$path")
        .post(REQUEST_BODY.toRequestBody("application/json".toMediaType()))
        .build()

    private fun recorded(): NetworkTaskRecord {
        runBlocking { store.awaitIdle() }
        return store.snapshot.value.tasks.single()
    }

    @Test
    fun `compressed response outcome should have wire and decoded sizes`() {
        client.newCall(request("/gzip")).execute().use { it.body.string() }

        val task = recorded()
        val transfer = assertNotNull(task.metrics?.transferSize)
        assertEquals(text.length.toLong(), task.responseBodySize)
        assertEquals(compressed.size.toLong(), transfer.responseBodyBytesReceived)
        assertEquals(REQUEST_BODY.length.toLong(), transfer.requestBodyBytesSent)
        assertTrue(transfer.requestHeaderBytesSent > 0)
        assertTrue(transfer.responseHeaderBytesReceived > 0)
    }

    @Test
    fun `finished stream outcome should have the received size`() {
        client.newCall(request("/stream")).execute().use { it.body.string() }

        val task = recorded()
        assertEquals(TaskState.SUCCESS, task.state)
        assertEquals(EVENT.length.toLong(), task.metrics?.transferSize?.responseBodyBytesReceived)
    }

    @Test
    fun `cancelled stream outcome should keep the size received so far`() {
        val call = client.newCall(request("/endless"))
        call.execute().use { response ->
            response.body.source().readUtf8(EVENT.length.toLong())
            call.cancel()
            assertFailsWith<IOException> { response.body.source().readByte() }
        }

        val task = recorded()
        assertEquals(EVENT.length.toLong(), task.responseBodySize)
        assertEquals(EVENT.length.toLong(), task.metrics?.transferSize?.responseBodyBytesReceived)
    }
}
