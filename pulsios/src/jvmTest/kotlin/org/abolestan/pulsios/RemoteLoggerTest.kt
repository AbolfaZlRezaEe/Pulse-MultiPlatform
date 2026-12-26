package org.abolestan.pulsios

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.Buffer
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.remote.DesktopRemoteTransport
import org.abolestan.pulsios.remote.RemoteChannel
import org.abolestan.pulsios.remote.RemoteConnectionState
import org.abolestan.pulsios.remote.RemoteEncoder
import org.abolestan.pulsios.remote.RemoteKey
import org.abolestan.pulsios.remote.RemoteLogger
import org.abolestan.pulsios.remote.RemotePacket
import org.abolestan.pulsios.remote.RemotePacketReader
import org.abolestan.pulsios.remote.RemoteServer
import org.abolestan.pulsios.remote.RemoteSettingsStorage
import org.abolestan.pulsios.remote.RemoteTransport
import org.abolestan.pulsios.sample.SampleInspector
import org.abolestan.pulsios.sample.SampleTraffic
import org.abolestan.pulsios.ui.state.InspectorController
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class RemoteLoggerTest {
    private companion object {
        const val SERVER = "inspector.remoteServer"
        const val PASSCODE = "inspector.remotePasscode"
    }

    private class FakeChannel : RemoteChannel {
        val sent = Channel<RemotePacket>(Channel.UNLIMITED)
        val incoming = Channel<ByteArray>(Channel.UNLIMITED)
        private val reader = RemotePacketReader()

        override suspend fun read(): ByteArray? = incoming.receiveCatching().getOrNull()

        override suspend fun write(data: ByteArray) {
            reader.append(data)
            while (true) sent.trySend(reader.next() ?: return)
        }

        override fun close() {
            incoming.close()
        }

        suspend fun next(code: Int): RemotePacket {
            while (true) sent.receive().let { if (it.code == code) return it }
        }
    }

    private class FakeTransport(
        private val server: RemoteServer = RemoteServer("Mac", isProtected = true),
    ) : RemoteTransport {
        val channel = FakeChannel()
        val key = MutableStateFlow<ByteArray?>(null)

        override fun browse(): Flow<List<RemoteServer>> = MutableStateFlow(listOf(server))

        override suspend fun connect(
            server: RemoteServer,
            key: ByteArray?,
        ): RemoteChannel {
            this.key.value = key
            return channel
        }
    }

    private val directory: File = Files.createTempDirectory("inspector_remote").toFile()
    private val controller: InspectorController = SampleInspector.emptyController(directory)
    private val recorder = NetworkRecorder(controller.store)
    private val encoder = RemoteEncoder()
    private val storage = RemoteSettingsStorage(FileSystem.SYSTEM, directory.toOkioPath())

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun logger(transport: RemoteTransport) = RemoteLogger(
        store = controller.store,
        session = controller.platform.session(controller.store.currentSessionId, 0),
        transport = transport,
        storage = storage,
        dispatcher = Dispatchers.Default.limitedParallelism(1),
    )

    private fun json(packet: RemotePacket): JsonObject =
        Json.parseToJsonElement(packet.body.decodeToString()).jsonObject

    private fun record(body: ByteArray): String {
        val id = recorder.start(
            RequestRecord(
                url = "https://example.com/api?token=s3cr3t",
                method = "POST",
                headers = mapOf("Authorization" to "Bearer s3cr3t"),
            ),
        )
        recorder.complete(
            id,
            TaskCompletion(response = ResponseRecord(200), responseBody = body, responseBodySize = body.size.toLong()),
        )
        return id
    }

    @Test
    fun `remote outcome should stay off until it is enabled`() = runBlocking {
        val transport = FakeTransport()
        val logger = logger(transport)

        logger.start()
        delay(300)

        assertFalse(logger.state.value.isEnabled)
        assertTrue(logger.state.value.servers.isEmpty())
        assertNull(transport.key.value)
    }

    @Test
    fun `remote session outcome should send redacted events and open tasks`() = runBlocking {
        val transport = FakeTransport()
        val logger = logger(transport)
        logger.start()
        logger.setEnabled(true)
        withTimeout(5.seconds) { logger.state.first { it.servers.isNotEmpty() } }

        logger.connect(logger.state.value.servers.single(), "1234")
        val hello = json(withTimeout(5.seconds) { transport.channel.next(0) })
        assertEquals("4.0.0", hello.getValue("version").jsonPrimitive.content)
        assertEquals(
            controller.store.currentSessionId,
            hello.getValue("session").jsonObject.getValue("id").jsonPrimitive.content,
        )
        assertContentEquals(RemoteKey.bytes(RemoteKey.derive("1234")), transport.key.value)
        transport.channel.incoming.send(encoder.packet(1, """{"version":"5.0.0"}""".encodeToByteArray()))
        transport.channel.incoming.send(encoder.packet(3))
        withTimeout(5.seconds) { logger.state.first { it.canOpenOnMac } }

        val completed = async { transport.channel.next(10) }
        val body = """{"ok":true}""".encodeToByteArray()
        val id = record(body)
        val packet = Buffer().write(withTimeout(5.seconds) { completed.await() }.body)
        val sizes = List(3) { packet.readInt() }
        val event = packet.readUtf8(sizes[0].toLong())
        assertFalse("s3cr3t" in event)
        assertTrue(id in event)
        assertContentEquals(body, packet.readByteArray())

        logger.open(controller.store.snapshot.first { it.tasks.isNotEmpty() }.tasks.single())
        val open = withTimeout(5.seconds) { transport.channel.next(13) }.body.decodeToString()
        assertTrue("openTaskDetails" in open)
        assertTrue("responseBody" in open)

        val saved = storage.load()
        assertEquals(listOf("Mac"), saved.knownServers)
        assertFalse("1234" in saved.keys.values)

        logger.setEnabled(false)
        withTimeout(5.seconds) { logger.state.first { it.connection == RemoteConnectionState.DISCONNECTED } }
        assertFalse(storage.load().isEnabled)
    }

    @Test
    fun `remote key should not be sent to an unprotected server`() = runBlocking {
        val transport = FakeTransport(RemoteServer("Mac"))
        val logger = logger(transport)
        logger.start()
        logger.setEnabled(true)
        val server = withTimeout(5.seconds) { logger.state.first { it.servers.isNotEmpty() } }.servers.single()

        logger.connect(server, "1234")
        withTimeout(10.seconds) { logger.state.first { it.failure != null } }

        assertNull(transport.key.value)
        assertFalse(logger.state.value.canOpenOnMac)
    }

    @Test
    fun `real pulse receiver outcome should connect`() = runBlocking {
        val name = System.getProperty(SERVER)?.takeIf { it.isNotEmpty() } ?: return@runBlocking
        val passcode = System.getProperty(PASSCODE)?.takeIf { it.isNotEmpty() }
        val logger = logger(DesktopRemoteTransport())
        logger.start()
        logger.setEnabled(true)
        val server = withTimeout(20.seconds) {
            assertNotNull(logger.state.first { state -> state.servers.any { it.name == name } }.servers.find { it.name == name })
        }
        assertEquals(passcode != null, server.isProtected)
        if (passcode != null) {
            logger.connect(server, "wrong")
            withTimeout(10.seconds) { logger.state.first { it.failure != null } }
            logger.failureShown()
        }
        logger.connect(server, passcode)
        withTimeout(10.seconds) { logger.state.first { it.canOpenOnMac } }
        delay(1.seconds)
        SampleTraffic.fill(recorder)
        record(ByteArray(3_000_000) { (it % 90 + 33).toByte() })
        controller.store.awaitIdle()
        logger.open(controller.store.snapshot.first { it.tasks.size > 5 && it.messages.isNotEmpty() }.tasks.first())
        logger.open(controller.store.snapshot.value.messages.first())
        delay(8.seconds)
        assertEquals(RemoteConnectionState.CONNECTED, logger.state.value.connection)
    }
}
