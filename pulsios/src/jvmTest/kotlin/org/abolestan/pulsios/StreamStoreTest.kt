package org.abolestan.pulsios

import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.archive.ArchiveImporter
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.export.ShareFormat
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.model.stream.StreamProtocol
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.query.ConsoleFilters
import org.abolestan.pulsios.query.filter.FilterEngine
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.recording.MqttQos
import org.abolestan.pulsios.recording.MqttRecording
import org.abolestan.pulsios.recording.SocketIoRecording
import org.abolestan.pulsios.recording.StreamRecording
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.sample.SampleInspector
import org.abolestan.pulsios.sample.SampleStreams
import org.abolestan.pulsios.search.SearchEngine
import org.abolestan.pulsios.search.SearchScope
import org.abolestan.pulsios.stream.StreamEvent
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StreamStoreTest {
    private companion object {
        const val OUTPUT = "inspector.archiveOutput"
    }

    private val directory: File = Files.createTempDirectory("inspector_stream_store").toFile()
    private val controller = SampleInspector.emptyController(File(directory, "source"))
    private val store = controller.store
    private val recorder = NetworkRecorder(store)

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun recording(protocol: StreamProtocol): StreamRecording = StreamRecording(
        recorder = recorder,
        url = SampleStreams.MQTT_URL,
        method = "CONNECT",
        headers = emptyMap(),
        protocol = protocol,
        taskType = TaskType.STREAM,
    )

    private fun tasks() = runBlocking {
        store.awaitIdle()
        store.snapshot.value.tasks
    }

    private fun message(text: String): StreamEvent = StreamEvent(
        kind = StreamEventKind.MESSAGE,
        direction = StreamDirection.RECEIVED,
        payload = text.encodeToByteArray(),
    )

    @Test
    fun `event limit outcome should drop the oldest events`() {
        val id = recorder.start(RequestRecord("ws://host/", "GET"))
        recorder.openStream(id, StreamProtocol.WEB_SOCKET)
        repeat(12_000) { recorder.streamEvents(id) { listOf(message("$it")) } }

        val task = tasks().single()
        val live = runBlocking { store.streamEvents(task) }
        val stream = assertNotNull(task.stream)
        assertEquals(12_000, stream.eventCount)
        assertEquals("11999", live.last().text)
        assertEquals(stream.eventCount - live.size, stream.droppedCount)
        assertTrue(live.size in 5_000..10_000)
        assertEquals(live, store.storedStreamEvents(task))
    }

    @Test
    fun `large payload outcome should be truncated`() {
        val id = recorder.start(RequestRecord("ws://host/", "GET"))
        recorder.openStream(id, StreamProtocol.WEB_SOCKET)
        recorder.streamEvents(id) { listOf(message("a".repeat(400_000))) }

        val event = store.storedStreamEvents(tasks().single()).single()
        assertTrue(event.isTruncated)
        assertEquals(400_000, event.size)
        assertEquals(262_144, event.text.length)
    }

    @Test
    fun `mqtt recording outcome should keep the topic and delivery options`() {
        val mqtt = MqttRecording(recording(StreamProtocol.MQTT))
        mqtt.connecting("client")
        mqtt.connected()
        mqtt.subscribed("home/#", MqttQos.AT_LEAST_ONCE)
        mqtt.published("home/a", "{\"otp\":\"1234\"}".encodeToByteArray(), MqttQos.EXACTLY_ONCE, true)
        mqtt.received("home/b", byteArrayOf(0, 1))
        mqtt.unsubscribed("home/#")
        mqtt.disconnected()

        val task = tasks().single()
        val events = store.storedStreamEvents(task)
        assertEquals(TaskState.SUCCESS, task.state)
        assertEquals(7, events.size)
        val published = events[3]
        assertEquals("home/a", published.name)
        assertEquals("{\"otp\":\"<private>\"}", published.text)
        assertEquals(listOf("2", "true"), published.attributes.values.toList())
        assertNotNull(events[4].binary)
    }

    @Test
    fun `socket io recording outcome should fail with the error`() {
        val socket = SocketIoRecording(recording(StreamProtocol.SOCKET_IO))
        socket.connected("/chat")
        socket.sent("join", "{\"token\":\"abc\"}", "/chat", 3)
        socket.failed(IllegalStateException("gone"))

        val task = tasks().single()
        val events = store.storedStreamEvents(task)
        assertEquals("gone", task.error?.shortDescription)
        assertEquals("{\"token\":\"<private>\"}", events[1].text)
        assertEquals(StreamEventKind.ERROR, events.last().kind)
    }

    @Test
    fun `recording before start outcome should store nothing`() {
        Pulsios.recordMqtt("mqtt://host").connecting("client")

        assertTrue(tasks().isEmpty())
    }

    @Test
    fun `interrupted stream outcome should be restored in the next session`() {
        val id = recorder.start(RequestRecord("ws://host/", "GET"))
        recorder.openStream(id, StreamProtocol.WEB_SOCKET)
        repeat(3) { recorder.streamEvents(id) { listOf(message("$it")) } }
        tasks()
        store.close()
        runBlocking { store.awaitIdle() }
        val sessions = File(directory, "source/sessions")
        val target = File(directory, "target/sessions").apply { mkdirs() }
        sessions.listFiles()!!.single().copyRecursively(File(target, "old"))
        val session = File(target, "old/session.json")
        session.writeText(session.readText().replace(store.currentSessionId, "old"))
        val tasksFile = File(target, "old/tasks.jsonl")
        tasksFile.writeText(tasksFile.readText().replace(store.currentSessionId, "old"))

        val next = SampleInspector.emptyController(File(directory, "target")).store
        runBlocking { next.awaitIdle() }
        val task = next.snapshot.value.tasks.single()
        assertEquals(TaskState.FAILURE, task.state)
        assertEquals(3, task.stream?.eventCount)
        assertEquals(3, next.storedStreamEvents(task).size)
    }

    @Test
    fun `search and filter outcome should find stream events`() {
        SampleStreams.fill(recorder)
        val tasks = tasks()
        val engine = SearchEngine(
            term = "kitchen",
            options = StringOptions(),
            scopes = setOf(SearchScope.STREAM_EVENTS),
            streamEvents = store::storedStreamEvents,
        ) { _, _ -> null }
        val found = tasks.mapNotNull { engine.search(InspectorEntry.Task(it)) }
        assertEquals(SearchScope.STREAM_EVENTS, found.single().occurrences.single().scope)

        val filter = FilterEngine(ConsoleFilters(streamProtocol = StreamProtocol.SOCKET_IO), emptySet())
        assertEquals(listOf(SampleStreams.SOCKET_IO_URL), tasks.filter { filter.matches(InspectorEntry.Task(it)) }.map { it.url })
    }

    @Test
    fun `share outcome should include the events`() {
        SampleStreams.fill(recorder)
        val entries = tasks().map { InspectorEntry.Task(it) }
        fun share(format: ShareFormat): String =
            runBlocking { controller.exporter.data(entries, format) }.decodeToString()

        listOf(ShareFormat.TEXT, ShareFormat.HTML).map(::share).forEach { text ->
            assertTrue("home/kitchen/temperature" in text)
            assertTrue("heartbeat" in text)
            assertFalse("secret-token" in text)
        }
        assertTrue("_webSocketMessages" in share(ShareFormat.HAR))
        assertTrue("_eventSourceMessages" in share(ShareFormat.HAR))
    }

    @Test
    fun `archive outcome should restore the events`() {
        SampleStreams.fill(recorder)
        val source = tasks()
        val file = File(directory, "streams.pulse")
        file.writeBytes(
            runBlocking { controller.exporter.data(source.map { InspectorEntry.Task(it) }, ShareFormat.ARCHIVE) },
        )
        System.getProperty(OUTPUT)?.takeIf { it.isNotEmpty() }?.let { file.copyTo(File("$it.streams.pulse"), overwrite = true) }
        val target = SampleInspector.emptyController(File(directory, "archive"))
        ArchiveImporter(target.store, FileSystem.SYSTEM, target.platform.workDirectory)
            .import(file.toOkioPath(), file.name)
        runBlocking { target.store.awaitIdle() }

        val restored = target.store.snapshot.value.tasks
        assertEquals(source.map { it.stream }, restored.map { it.stream })
        assertEquals(source.map(store::storedStreamEvents), restored.map(target.store::storedStreamEvents))
        assertNull(restored.last().responseBody)
        assertNotNull(restored.first().responseBody)
    }
}
