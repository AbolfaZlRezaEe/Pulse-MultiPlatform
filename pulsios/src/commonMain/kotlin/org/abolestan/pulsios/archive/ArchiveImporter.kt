package org.abolestan.pulsios.archive

import okio.FileSystem
import okio.Path
import org.abolestan.pulsios.store.InspectorStore

internal class ArchiveImporter(
    private val store: InspectorStore,
    private val fileSystem: FileSystem,
    private val temporaryDirectory: Path,
    private val sizeLimit: Long = SIZE_LIMIT,
    private val extractedLimit: Long = EXTRACTED_LIMIT,
) {
    companion object {
        private const val SIZE_LIMIT = 512L * 1_048_576
        private const val EXTRACTED_LIMIT = 2_048L * 1_048_576
    }

    private fun checked(file: Path): Path {
        val size = fileSystem.metadata(file).size ?: 0
        require(size <= sizeLimit) { "The archive is too large" }
        return file
    }

    fun import(
        file: Path,
        name: String,
    ): Set<String> = ArchiveReader(fileSystem, temporaryDirectory, checked(file)).use { reader ->
        val tasks = reader.tasks().groupBy { it.sessionId }
        val messages = reader.messages().groupBy { it.sessionId }
        val sessions = reader.sessions().filter { it.id in tasks || it.id in messages }
        require(sessions.isNotEmpty()) { "The archive is empty" }
        var extracted = 0L
        sessions.map { session ->
            store.importSession(
                session = session.copy(archiveName = name),
                tasks = tasks[session.id].orEmpty(),
                messages = messages[session.id].orEmpty(),
                readBody = { fileName ->
                    reader.body(fileName)?.also {
                        extracted += it.size
                        require(extracted <= extractedLimit) { "The archive is too large" }
                    }
                },
                streamEvents = reader::streamEvents,
            )
        }.toSet()
    }
}
