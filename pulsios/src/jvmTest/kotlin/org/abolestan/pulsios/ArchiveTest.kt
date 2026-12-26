package org.abolestan.pulsios

import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.archive.ArchiveImporter
import org.abolestan.pulsios.export.ShareFormat
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.sample.SampleInspector
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.ui.state.InspectorController
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ArchiveTest {
    private companion object {
        const val PULSE_ARCHIVE = "inspector.pulseArchive"
        const val OUTPUT = "inspector.archiveOutput"
    }

    private val directory: File = Files.createTempDirectory("inspector_archive").toFile()
    private val controller = SampleInspector.controller(File(directory, "source"))

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun entries(snapshot: InspectorSnapshot): List<InspectorEntry> =
        snapshot.tasks.map { InspectorEntry.Task(it) } + snapshot.messages.map { InspectorEntry.Message(it) }

    private fun export(): ByteArray = runBlocking {
        controller.store.awaitIdle()
        controller.exporter.data(entries(controller.store.snapshot.value), ShareFormat.ARCHIVE)
    }

    private fun imported(file: File): InspectorController {
        val target = SampleInspector.emptyController(File(directory, "target"))
        val importer = ArchiveImporter(target.store, FileSystem.SYSTEM, target.platform.workDirectory)
        target.selectedSessions = importer.import(file.toOkioPath(), file.name)
        runBlocking { target.store.awaitIdle() }
        return target
    }

    private fun comparable(task: NetworkTaskRecord): NetworkTaskRecord = task.copy(
        id = "",
        sessionId = "",
        originalRequest = task.originalRequest.copy(options = emptyMap()),
        currentRequest = null,
        error = task.error?.copy(shortDescription = ""),
        requestBody = null,
        responseBody = null,
        metrics = null,
        completedUnitCount = 0,
        totalUnitCount = 0,
    )

    @Test
    fun `exported archive outcome should open with the same content`() {
        val file = File(directory, "logs.pulse").apply { writeBytes(export()) }
        System.getProperty(OUTPUT)?.takeIf { it.isNotEmpty() }?.let { file.copyTo(File(it), overwrite = true) }

        val source = controller.store.snapshot.value
        val target = imported(file)
        val result = target.store.snapshot.value
        val session = result.sessions.single { it.id in target.selectedSessions }

        assertTrue(session.isImported)
        assertEquals("logs.pulse", session.archiveName)
        val finished = source.tasks.filter { it.response != null || it.error != null }
        val restored = result.tasks.filter { it.response != null || it.error?.code == -1001 }
        assertEquals(finished.map(::comparable), restored.map(::comparable))
        assertEquals(
            source.messages.map { it.copy(id = "", sessionId = "") },
            result.messages.map { it.copy(id = "", sessionId = "") },
        )
        finished.zip(restored).forEach { (before, after) ->
            assertContentEquals(controller.body(before, false), target.body(after, false))
            assertEquals(before.metrics?.transactions?.size, after.metrics?.transactions?.size)
            assertEquals(before.metrics?.transferSize, after.metrics?.transferSize)
        }
    }

    @Test
    fun `archive written by pulse outcome should open`() {
        val file = System.getProperty(PULSE_ARCHIVE)?.takeIf { it.isNotEmpty() }?.let(::File) ?: return
        val target = imported(file)
        val snapshot = target.store.snapshot.value

        val message = snapshot.messages.single()
        assertEquals("Hello", message.text)
        assertEquals("File.swift", message.file)
        assertEquals(12, message.line)
        assertEquals(mapOf("k" to "v"), message.metadata)
        assertEquals(2, snapshot.tasks.size)
        assertEquals(9000 * 7, assertNotNull(target.body(snapshot.tasks.first(), false)).size)
        assertEquals("a.0", snapshot.tasks.firstNotNullOf { it.error?.decodingError }.formattedPath)
    }

    @Test
    fun `broken file outcome should be refused`() {
        val file = File(directory, "broken.pulse").apply { writeText("not an archive") }

        assertFails { imported(file) }
    }
}
