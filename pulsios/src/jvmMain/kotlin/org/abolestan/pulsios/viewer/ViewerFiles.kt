package org.abolestan.pulsios.viewer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.archive.ArchiveImporter
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.store.FileChannelSessionLock
import org.abolestan.pulsios.store.InspectorStore
import org.abolestan.pulsios.store.StoreConfiguration
import java.io.File
import java.nio.file.Files
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

internal class ViewerFiles {
    private companion object {
        val CLOSE_TIMEOUT = 2.seconds
    }

    private val _files = MutableStateFlow(emptyList<OpenedFile>())
    val files: StateFlow<List<OpenedFile>> = _files.asStateFlow()
    private val opening = Mutex()

    suspend fun open(source: File): OpenedFile? = opening.withLock {
        _files.value.firstOrNull { it.source == source.absoluteFile }?.let { return it }
        withContext(Dispatchers.IO) { runCatching { read(source.absoluteFile) }.getOrNull() }
            ?.also { opened -> _files.update { it + opened } }
    }

    fun close(id: String): Job? {
        val closed = _files.value.firstOrNull { it.id == id } ?: return null
        _files.update { files -> files.filterNot { it.id == id } }
        return closed.store.shutdown().also { it.invokeOnCompletion { closed.directory.deleteRecursively() } }
    }

    fun closeAll() {
        val closing = _files.value.mapNotNull { close(it.id) }
        runBlocking { withTimeoutOrNull(CLOSE_TIMEOUT) { closing.joinAll() } }
    }

    private suspend fun read(source: File): OpenedFile {
        val directory = Files.createTempDirectory("pulsios-session").toFile()
        val store = InspectorStore(
            fileSystem = FileSystem.SYSTEM,
            rootDirectory = File(directory, "store").toOkioPath(),
            sessionLock = FileChannelSessionLock(),
            session = SessionRecord(
                id = Uuid.random().toString(),
                createdAt = Clock.System.now().toEpochMilliseconds(),
                appName = "",
                appVersion = "",
                deviceName = "",
                systemName = "",
            ),
            dispatcher = Dispatchers.IO.limitedParallelism(1),
            configuration = StoreConfiguration(sizeLimit = Long.MAX_VALUE),
        )
        try {
            store.isCurrentSessionHidden = true
            val importer = ArchiveImporter(store, FileSystem.SYSTEM, File(directory, "work").toOkioPath())
            val sessionIds = importer.import(source.toOkioPath(), source.name)
            store.awaitIdle()
            return OpenedFile(
                id = Uuid.random().toString(),
                name = source.name,
                source = source,
                directory = directory,
                store = store,
                sessionIds = sessionIds,
            )
        } catch (error: Throwable) {
            store.shutdown().join()
            directory.deleteRecursively()
            throw error
        }
    }
}
