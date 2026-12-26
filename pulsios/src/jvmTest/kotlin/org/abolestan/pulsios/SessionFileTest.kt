package org.abolestan.pulsios

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.archive.ArchiveImporter
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.export.ShareFormat
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.platform.DesktopInspectorPlatform
import org.abolestan.pulsios.sample.SampleInspector
import org.abolestan.pulsios.sample.SampleStreams
import org.abolestan.pulsios.store.InspectorStore
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.viewer.ViewerFiles
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SessionFileTest {
    private val directory: File = Files.createTempDirectory("pulsios_session_file").toFile()
    private val files = ViewerFiles()

    @AfterTest
    fun tearDown() {
        files.closeAll()
        directory.deleteRecursively()
    }

    private fun export(controller: InspectorController): File = runBlocking {
        controller.store.awaitIdle()
        val snapshot = controller.store.snapshot.value
        val session = snapshot.sessions.first { session -> snapshot.tasks.any { it.sessionId == session.id } }
        val entries = snapshot.tasks.filter { it.sessionId == session.id }.map { InspectorEntry.Task(it) } +
            snapshot.messages.filter { it.sessionId == session.id }.map { InspectorEntry.Message(it) }
        File(directory, "session.pulse").apply {
            writeBytes(controller.exporter.data(entries, ShareFormat.ARCHIVE))
        }
    }

    @Test
    fun `session that was never closed outcome should export and open with everything`() = runBlocking {
        val killed = SampleInspector.controller(File(directory, "device"))
        killed.store.awaitIdle()
        val source = killed.store.snapshot.value
        val after = File(directory, "after-kill")
        File(directory, "device").copyRecursively(after)
        val platform = DesktopInspectorPlatform(after)
        val relaunched = InspectorStore(
            fileSystem = FileSystem.SYSTEM,
            rootDirectory = after.toOkioPath(),
            sessionLock = platform.sessionLock,
            session = platform.session("next-launch", System.currentTimeMillis()),
            dispatcher = Dispatchers.IO.limitedParallelism(1),
        )
        val history = InspectorController(relaunched, platform, Dispatchers.Unconfined)
        relaunched.awaitIdle()

        val opened = assertNotNull(files.open(export(history)))
        val result = opened.store.snapshot.value

        assertEquals(1, opened.sessionIds.size)
        assertEquals(opened.sessionIds, result.sessions.map { it.id }.toSet())
        assertEquals(source.tasks.size, result.tasks.size)
        assertEquals(source.messages.size, result.messages.size)
        assertEquals(
            source.tasks.map { it.originalRequest.headers to it.response?.headers },
            result.tasks.map { it.originalRequest.headers to it.response?.headers },
        )
        source.tasks.zip(result.tasks).forEach { (before, after) ->
            assertEquals(before.metrics?.transactions?.size, after.metrics?.transactions?.size)
            if (before.responseBody != null) {
                assertContentEquals(killed.body(before, false), opened.store.readBody(after.sessionId, after.responseBody?.fileName))
            }
        }
    }

    @Test
    fun `stream events outcome should survive the file`() = runBlocking {
        val controller = SampleInspector.emptyController(File(directory, "streams"))
        SampleStreams.fill(NetworkRecorder(controller.store))
        controller.store.awaitIdle()
        val source = controller.store.snapshot.value.tasks.map { controller.store.streamEvents(it) }

        val opened = assertNotNull(files.open(export(controller)))
        val result = opened.store.snapshot.value.tasks.map { opened.store.streamEvents(it) }

        assertTrue(source.any { it.isNotEmpty() })
        assertEquals(source, result)
    }

    @Test
    fun `file unpacking past the limit outcome should be refused`() = runBlocking {
        val source = export(SampleInspector.controller(File(directory, "unpacked")))
        val target = SampleInspector.emptyController(File(directory, "target"))
        val importer = ArchiveImporter(
            store = target.store,
            fileSystem = FileSystem.SYSTEM,
            temporaryDirectory = File(directory, "work").toOkioPath(),
            extractedLimit = 1,
        )

        assertTrue(runCatching { importer.import(source.toOkioPath(), source.name) }.isFailure)
        target.store.awaitIdle()

        assertTrue(target.store.snapshot.value.tasks.isEmpty())
    }

    @Test
    fun `closed file outcome should leave nothing behind`() = runBlocking {
        val opened = assertNotNull(files.open(export(SampleInspector.controller(File(directory, "closed")))))

        files.closeAll()

        assertFalse(opened.directory.exists())
    }

    @Test
    fun `damaged or oversized file outcome should fail cleanly`() = runBlocking {
        val whole = export(SampleInspector.controller(File(directory, "whole"))).readBytes()
        val random = File(directory, "random.pulse").apply { writeBytes(ByteArray(4_096) { (it * 31).toByte() }) }
        val truncated = File(directory, "cut.pulse").apply { writeBytes(whole.copyOf(whole.size / 2)) }
        val huge = File(directory, "huge.pulse")
        RandomAccessFile(huge, "rw").use { it.setLength(600L * 1_048_576) }

        assertNull(files.open(random))
        assertNull(files.open(truncated))
        assertNull(files.open(huge))
        assertTrue(files.files.value.isEmpty())
    }
}
