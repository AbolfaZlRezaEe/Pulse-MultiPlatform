package org.abolestan.pulsios.store

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import org.abolestan.pulsios.model.SessionRecord
import kotlin.time.Clock

internal class StoreFiles(
    private val fileSystem: FileSystem,
    private val rootDirectory: Path,
    private val json: Json,
) {
    companion object {
        const val SESSIONS_DIRECTORY = "sessions"
        const val TASKS_JOURNAL = "tasks.jsonl"
        const val MESSAGES_JOURNAL = "messages.jsonl"
        const val SESSION_FILE = "session.json"
        const val LOCK_FILE = "lock"
        private const val ORPHAN_AGE_MILLIS = 3_600_000L
    }

    fun storedSessionDirectories(): List<Path> =
        fileSystem.listOrNull(rootDirectory / SESSIONS_DIRECTORY).orEmpty()

    fun readSession(directory: Path): SessionRecord? = runCatching {
        json.decodeFromString(
            SessionRecord.serializer(),
            fileSystem.read(directory / SESSION_FILE) { readUtf8() },
        )
    }.getOrNull()

    fun isEmptySession(directory: Path): Boolean = listOf(TASKS_JOURNAL, MESSAGES_JOURNAL)
        .all { (fileSystem.metadataOrNull(directory / it)?.size ?: 0) == 0L }

    fun isOrphan(directory: Path): Boolean {
        if (fileSystem.exists(directory / SESSION_FILE)) return false
        val modifiedAt = fileSystem.metadataOrNull(directory)?.lastModifiedAtMillis ?: return true
        return Clock.System.now().toEpochMilliseconds() - modifiedAt > ORPHAN_AGE_MILLIS
    }

    fun <T> readJournal(
        file: Path,
        serializer: KSerializer<T>,
        onRecord: (T) -> Unit,
    ) {
        if (!fileSystem.exists(file)) return
        fileSystem.read(file) {
            while (true) {
                val line = readUtf8Line() ?: break
                runCatching { json.decodeFromString(serializer, line) }.onSuccess(onRecord)
            }
        }
    }

    fun <T> writeJournal(
        file: Path,
        serializer: KSerializer<T>,
        records: List<T>,
    ) = fileSystem.write(file) {
        records.forEach { writeUtf8(json.encodeToString(serializer, it)).writeByte('\n'.code) }
    }

    fun directorySize(directory: Path): Long = runCatching {
        fileSystem.listRecursively(directory).sumOf { path ->
            fileSystem.metadataOrNull(path)?.takeIf { it.isRegularFile }?.size ?: 0
        }
    }.getOrDefault(0)
}
