package org.abolestan.pulsios.link

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.sample.SampleInspector
import org.abolestan.pulsios.store.InspectorStore
import org.abolestan.pulsios.viewer.ViewerServer
import java.io.File
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class ViewerLinkEndToEndTest {
    private val directory: File = Files.createTempDirectory("pulsios_link").toFile()
    private val port = ServerSocket(0).use { it.localPort }
    private val controller = SampleInspector.controller(File(directory, "device"))
    private val store: InspectorStore = controller.store
    private val session = controller.platform.session(store.currentSessionId, System.currentTimeMillis())
    private var server = server()
    private var link = link("device-vault")

    @AfterTest
    fun tearDown() {
        link.close()
        server.close()
        directory.deleteRecursively()
    }

    private fun server(): ViewerServer = ViewerServer(
        directory = File(directory, "viewer"),
        name = "Test Mac",
        vault = DesktopPairingVault(File(directory, "viewer-vault")),
        preferredPort = port,
        isAdvertised = false,
    ).also { it.start() }

    private fun link(vault: String): ViewerLink = ViewerLink(
        store = store,
        session = session,
        environment = LinkEnvironment(
            transport = LoopbackTransport(),
            vault = DesktopPairingVault(File(directory, vault)),
            platformName = "Test",
            addresses = listOf("127.0.0.1:$port"),
        ),
    ).also { it.start() }

    private suspend fun until(condition: () -> Boolean) = withTimeout(30.seconds) {
        while (!condition()) delay(50)
    }

    private fun mirrored(): InspectorStore? = server.state.value.devices.singleOrNull()?.let { server.store(it.id) }

    private fun message(text: String): LogMessageRecord = LogMessageRecord(
        id = store.newId(),
        sessionId = store.currentSessionId,
        createdAt = System.currentTimeMillis(),
        level = LogLevel.INFO,
        label = "test",
        text = text,
    )

    private suspend fun pair() {
        until { link.state.value.viewers.isNotEmpty() }
        link.pair(link.state.value.viewers.single().id)
        until { server.state.value.requests.isNotEmpty() && link.state.value.pairing?.code?.isNotEmpty() == true }
        assertEquals(link.state.value.pairing?.code, server.state.value.requests.single().code)
        link.answerPairing(true)
        server.answer(server.state.value.requests.single().id, true)
        until { link.state.value.viewers.singleOrNull()?.status == ViewerStatus.CONNECTED }
    }

    private suspend fun synchronised() {
        store.awaitIdle()
        val source = store.snapshot.value
        val tasks = source.tasks.filter { it.sessionId == source.currentSessionId }
        val messages = source.messages.filter { it.sessionId == source.currentSessionId }
        until {
            val target = mirrored()?.snapshot?.value ?: return@until false
            target.tasks.associateBy { it.id }.let { copies -> tasks.all { copies[it.id] == it } } &&
                target.messages.size == messages.size
        }
        val target = requireNotNull(mirrored())
        assertEquals(tasks.size, target.snapshot.value.tasks.size)
        assertEquals(messages.map { it.id }.toSet(), target.snapshot.value.messages.map { it.id }.toSet())
        tasks.forEach { task ->
            listOfNotNull(task.requestBody, task.responseBody).forEach { body ->
                until { target.readBody(target.currentSessionId, body.fileName) != null }
                assertContentEquals(
                    store.readBody(task.sessionId, body.fileName),
                    target.readBody(target.currentSessionId, body.fileName),
                )
            }
            assertEquals(store.streamEvents(task), target.streamEvents(task))
        }
    }

    @Test
    fun `unpaired device outcome should send nothing`() = runBlocking {
        until { link.state.value.viewers.isNotEmpty() }
        delay(1_000)

        assertTrue(server.state.value.devices.isEmpty())
        assertTrue(server.state.value.requests.isEmpty())
        assertEquals(ViewerStatus.AVAILABLE, link.state.value.viewers.single().status)
    }

    @Test
    fun `paired device outcome should stream, backfill after a viewer restart and unpair`() = runBlocking {
        pair()
        synchronised()
        store.addMessage { message("live") }
        synchronised()

        server.close()
        until { link.state.value.viewers.single().status != ViewerStatus.CONNECTED }
        store.addMessage { message("while away") }
        server = server()
        until { link.state.value.viewers.single().status == ViewerStatus.CONNECTED }
        synchronised()

        link.close()
        link = link("device-vault")
        until { link.state.value.viewers.singleOrNull()?.status == ViewerStatus.CONNECTED }
        synchronised()

        server.unpair(server.state.value.devices.single().id)
        until { link.state.value.viewers.none { it.isPaired } }
        assertTrue(server.state.value.devices.isEmpty())
    }

    @Test
    fun `viewer that forgot the device outcome should refuse it`() = runBlocking {
        pair()
        link.close()
        server.close()
        File(directory, "viewer-vault").deleteRecursively()
        server = server()
        link = link("device-vault")

        until {
            link.state.value.viewers.any { it.status == ViewerStatus.AVAILABLE || it.status == ViewerStatus.REFUSED }
        }
        delay(2_000)

        assertTrue(server.state.value.devices.isEmpty())
        assertTrue(link.state.value.viewers.none { it.status == ViewerStatus.CONNECTED })
    }

    @Test
    fun `rejected pairing outcome should store nothing`() = runBlocking {
        until { link.state.value.viewers.isNotEmpty() }
        link.pair(link.state.value.viewers.single().id)
        until { server.state.value.requests.isNotEmpty() }

        server.answer(server.state.value.requests.single().id, false)
        until { link.state.value.pairing?.isFailed == true }

        assertTrue(server.state.value.devices.isEmpty())
        assertTrue(link.state.value.viewers.none { it.isPaired })
    }
}
