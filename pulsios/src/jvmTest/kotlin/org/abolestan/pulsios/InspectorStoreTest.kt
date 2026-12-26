package org.abolestan.pulsios

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.capture.LogRecord
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.platform.DesktopInspectorPlatform
import org.abolestan.pulsios.store.InspectorStore
import org.abolestan.pulsios.store.StoreConfiguration
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InspectorStoreTest {
    private val directory: File = Files.createTempDirectory("inspector_store").toFile()

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun store(
        id: String,
        configuration: StoreConfiguration = StoreConfiguration(),
    ): InspectorStore {
        val platform = DesktopInspectorPlatform(directory)
        return InspectorStore(
            fileSystem = FileSystem.SYSTEM,
            rootDirectory = directory.toOkioPath(),
            sessionLock = platform.sessionLock,
            session = platform.session(id, System.currentTimeMillis()),
            dispatcher = Dispatchers.IO.limitedParallelism(1),
            configuration = configuration,
        )
    }

    private fun record(
        store: InspectorStore,
        body: String,
    ): String {
        val recorder = NetworkRecorder(store)
        val id = recorder.start(RequestRecord(url = "https://example.com/a", method = "GET"))
        recorder.complete(
            id,
            TaskCompletion(
                response = ResponseRecord(200),
                responseBody = body.encodeToByteArray(),
            ),
        )
        return id
    }

    @Test
    fun `second instance outcome should keep the data of a running instance`(): Unit = runBlocking {
        val first = store("first")
        record(first, "one")
        first.awaitIdle()

        val second = store("second")
        record(second, "two")
        second.removeAll()
        second.awaitIdle()

        val third = store("third")
        third.loadHistory()
        third.awaitIdle()
        val task = third.snapshot.value.tasks.single { it.sessionId == "first" }
        assertEquals("one", third.readBody("first", task.responseBody?.fileName)?.decodeToString())
    }

    @Test
    fun `reopened store outcome should load finished sessions`(): Unit = runBlocking {
        val first = store("first")
        record(first, "one")
        first.close()
        first.awaitIdle()

        val second = store("second")
        second.loadHistory()
        second.awaitIdle()

        assertEquals(listOf("first"), second.snapshot.value.tasks.map { it.sessionId })
        second.removeSessions(setOf("first"))
        second.awaitIdle()
        assertTrue(second.snapshot.value.tasks.isEmpty())
    }

    @Test
    fun `body over the size limit outcome should not be stored`(): Unit = runBlocking {
        val store = store("first", StoreConfiguration(bodySizeLimit = 2))
        record(store, "large")
        store.awaitIdle()

        val task = store.snapshot.value.tasks.single()
        assertNull(task.responseBody)
        assertEquals(5, task.responseBodySize)
    }

    @Test
    fun `failed task outcome should hide sensitive query items in error texts`(): Unit = runBlocking {
        val store = store("first")
        val recorder = NetworkRecorder(store)
        val id = recorder.start(RequestRecord(url = "https://a.b/a", method = "GET"))
        recorder.complete(
            id,
            TaskCompletion(
                error = ErrorRecord(
                    domain = "network",
                    code = 1,
                    description = "failed https://a.b/c?token=secret",
                    shortDescription = "https://a.b/c?token=secret",
                ),
            ),
        )
        store.awaitIdle()

        val error = store.snapshot.value.tasks.single().error
        assertNotNull(error)
        assertFalse("secret" in error.description)
        assertFalse("secret" in error.shortDescription)
    }

    @Test
    fun `pinned task outcome should survive reload`(): Unit = runBlocking {
        val first = store("first")
        val id = record(first, "one")
        first.setPinned(id, true)
        first.close()
        first.awaitIdle()

        val second = store("second")
        second.loadHistory()
        second.awaitIdle()

        assertNotNull(second.snapshot.value.tasks.singleOrNull { it.isPinned })
    }

    @Test
    fun `pinned task of an old session outcome should survive reload`(): Unit = runBlocking {
        val first = store("first")
        val id = record(first, "one")
        first.close()
        first.awaitIdle()
        val second = store("second")
        second.loadHistory()
        second.setPinned(id, true)
        second.close()
        second.awaitIdle()

        val third = store("third")
        third.loadHistory()
        third.awaitIdle()

        assertTrue(third.snapshot.value.tasks.single().isPinned)
    }

    @Test
    fun `interrupted write outcome should only lose the last record`(): Unit = runBlocking {
        val first = store("first")
        record(first, "one")
        first.close()
        first.awaitIdle()
        File(directory, "sessions/first/tasks.jsonl").appendText("{\"id\":\"broken")

        val second = store("second")
        second.loadHistory()
        second.awaitIdle()

        assertEquals("one".length.toLong(), second.snapshot.value.tasks.single().responseBodySize)
    }

    @Test
    fun `cleared current session outcome should keep recording`(): Unit = runBlocking {
        val first = store("first")
        record(first, "one")
        first.removeAll()
        record(first, "two")
        first.close()
        first.awaitIdle()

        val second = store("second")
        second.loadHistory()
        second.awaitIdle()

        val task = second.snapshot.value.tasks.single()
        assertEquals("two", second.readBody("first", task.responseBody?.fileName)?.decodeToString())
    }

    @Test
    fun `store over the size limit outcome should drop the oldest bodies`(): Unit = runBlocking {
        val store = store("first", StoreConfiguration(sizeLimit = 1_000))
        val ids = List(4) { record(store, "x".repeat(300)) }
        store.awaitIdle()

        val tasks = store.snapshot.value.tasks.associateBy { it.id }
        assertNull(tasks.getValue(ids.first()).responseBody)
        val last = tasks.getValue(ids.last())
        assertNotNull(store.readBody("first", last.responseBody?.fileName))
    }

    @Test
    fun `empty and old format sessions outcome should not be listed`(): Unit = runBlocking {
        val first = store("first")
        first.close()
        first.awaitIdle()
        File(directory, "sessions/old/tasks").mkdirs()
        File(directory, "sessions/old/tasks/a.json").writeText("{}")
        File(directory, "sessions/first/session.json").copyTo(File(directory, "sessions/old/session.json"))
        val second = store("second")
        record(second, "two")
        second.close()
        second.awaitIdle()

        val third = store("third")
        third.loadHistory()
        third.awaitIdle()

        assertEquals(setOf("second", "third"), third.snapshot.value.sessions.map { it.id }.toSet())
        assertFalse(File(directory, "sessions/old").exists())
        assertFalse(File(directory, "sessions/first").exists())
    }

    @Test
    fun `each run outcome should keep its own requests and messages`(): Unit = runBlocking {
        listOf("one", "two").forEach { run ->
            val store = store(run)
            record(store, run)
            NetworkRecorder(store).log(
                LogRecord(
                    level = LogLevel.INFO,
                    label = "run",
                    text = run,
                ),
            )
            store.close()
            store.awaitIdle()
        }

        val store = store("three")
        store.loadHistory()
        store.awaitIdle()

        val snapshot = store.snapshot.value
        assertEquals(listOf("one", "two"), snapshot.messages.map { it.sessionId })
        assertEquals(snapshot.messages.map { it.sessionId }, snapshot.messages.map { it.text })
        assertEquals(listOf("one", "two"), snapshot.tasks.map { it.sessionId })
    }
}
