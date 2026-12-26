package org.abolestan.pulsios.archive

import okio.FileSystem
import okio.Path
import org.abolestan.pulsios.store.InspectorStore

internal class ArchiveImporter(
    private val store: InspectorStore,
    private val fileSystem: FileSystem,
    private val temporaryDirectory: Path,
) {
    fun import(
        file: Path,
        name: String,
    ): Set<String> = ArchiveReader(fileSystem, temporaryDirectory, file).use { reader ->
        val tasks = reader.tasks().groupBy { it.sessionId }
        val messages = reader.messages().groupBy { it.sessionId }
        val sessions = reader.sessions().filter { it.id in tasks || it.id in messages }
        require(sessions.isNotEmpty()) { "The archive is empty" }
        sessions.map { session ->
            store.importSession(
                session = session.copy(archiveName = name),
                tasks = tasks[session.id].orEmpty(),
                messages = messages[session.id].orEmpty(),
                readBody = reader::body,
                streamEvents = reader::streamEvents,
            )
        }.toSet()
    }
}
