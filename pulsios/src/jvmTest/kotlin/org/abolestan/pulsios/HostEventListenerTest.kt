package org.abolestan.pulsios

import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class HostEventListenerTest {
    private companion object {
        const val REPLY = "HTTP/1.1 200 OK\r\nContent-Length: 4\r\nConnection: close\r\n\r\ndone"
        val DIRECTORY: File = Files.createTempDirectory("pulsios_listener").toFile()

        init {
            PulsiosDesktop.directory = DIRECTORY
        }
    }

    private val events = mutableListOf<String>()
    private val listener = object : EventListener() {
        override fun callStart(call: Call) {
            events += "callStart"
        }

        override fun connectionAcquired(
            call: Call,
            connection: Connection,
        ) {
            events += "connectionAcquired"
        }

        override fun responseHeadersEnd(
            call: Call,
            response: Response,
        ) {
            events += "responseHeadersEnd"
        }

        override fun callEnd(call: Call) {
            events += "callEnd"
        }
    }

    @Test
    fun `host event listener set before addPulsios should get the events and the call is recorded once`() {
        verify(
            path = "listener",
            client = OkHttpClient.Builder()
                .eventListener(listener)
                .addPulsios()
                .build(),
        )
    }

    @Test
    fun `adding Pulsios twice outcome should record once and call the host factory once`() {
        var created = 0
        val client = OkHttpClient.Builder()
            .eventListenerFactory {
                created++
                listener
            }
            .addPulsios()
            .build()
            .newBuilder()
            .addPulsios()
            .build()

        verify(
            path = "twice",
            client = client,
        )
        assertEquals(1, created)
    }

    private fun verify(
        path: String,
        client: OkHttpClient,
    ) {
        ServerSocket(0).use { server ->
            val serving = thread {
                server.accept().use { socket ->
                    val reader = socket.getInputStream().bufferedReader()
                    while (!reader.readLine().isNullOrEmpty()) Unit
                    socket.getOutputStream().write(REPLY.encodeToByteArray())
                    socket.getOutputStream().flush()
                }
            }
            val url = "http://127.0.0.1:${server.localPort}/$path"
            client.newCall(Request.Builder().url(url).build())
                .execute()
                .use { it.body.string() }
            serving.join()

            val task = runBlocking {
                Pulsios.store.awaitIdle()
                Pulsios.store.snapshot.value.tasks.single { it.url == url }
            }
            listOf("callStart", "connectionAcquired", "responseHeadersEnd", "callEnd").forEach { name ->
                assertEquals(1, events.count { it == name }, name)
            }
            assertContains(task.url, path)
            assertNotNull(task.metrics?.transactions?.single()?.remoteAddress)
        }
    }
}
