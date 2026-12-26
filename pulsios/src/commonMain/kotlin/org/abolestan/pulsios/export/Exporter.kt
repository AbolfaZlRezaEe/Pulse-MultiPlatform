package org.abolestan.pulsios.export

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.archive.ArchiveTemplates
import org.abolestan.pulsios.archive.ArchiveWriter
import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.format.formatFileDate
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.platform.InspectorPlatform

class Exporter(
    private val platform: InspectorPlatform,
    private val dispatcher: CoroutineDispatcher,
    private val sessions: () -> List<SessionRecord>,
    private val readBody: (NetworkTaskRecord, Boolean) -> ByteArray?,
    private val streamEvents: (NetworkTaskRecord) -> List<StreamEventRecord>,
) {
    private val renderer = TaskRenderer(readBody, streamEvents)

    suspend fun data(
        entries: List<InspectorEntry>,
        format: ShareFormat,
    ): ByteArray {
        val tasks = entries.filterIsInstance<InspectorEntry.Task>().map { it.task }
        return when (format) {
            ShareFormat.TEXT -> contents(entries).joinToString("\n\n———\n\n") { it.text }.encodeToByteArray()
            ShareFormat.HTML -> htmlDocument(contents(entries)).encodeToByteArray()
            ShareFormat.PDF -> platform.renderPdf(joined(contents(entries)))
            ShareFormat.CURL -> tasks.joinToString("\n\n") { curlCommand(it, readBody(it, true)) }.encodeToByteArray()
            ShareFormat.HAR -> HarExporter(readBody, streamEvents).export(tasks).encodeToByteArray()
            ShareFormat.ARCHIVE -> archive(entries)
        }
    }

    suspend fun share(
        entries: List<InspectorEntry>,
        format: ShareFormat,
        createdAt: Long,
    ) {
        platform.shareFile(
            name = "logs-${formatFileDate(createdAt)}.${format.extension}",
            data = withContext(dispatcher) { data(entries, format) },
            mimeType = format.mimeType,
        )
    }

    private suspend fun archive(entries: List<InspectorEntry>): ByteArray {
        val ids = entries.map { it.sessionId }.toSet()
        return ArchiveWriter(
            fileSystem = platform.fileSystem,
            temporaryDirectory = platform.workDirectory,
            templates = ArchiveTemplates.load(),
            readBody = readBody,
            streamEvents = streamEvents,
        ).write(
            sessions = sessions().filter { it.id in ids },
            tasks = entries.filterIsInstance<InspectorEntry.Task>().map { it.task },
            messages = entries.filterIsInstance<InspectorEntry.Message>().map { it.message },
        )
    }

    private suspend fun contents(entries: List<InspectorEntry>): List<StyledContent> = entries.map {
        when (it) {
            is InspectorEntry.Task -> renderer.full(it.task).build()
            is InspectorEntry.Message -> renderer.message(it.message).build()
        }
    }

    private fun joined(contents: List<StyledContent>): StyledContent {
        val document = TextDocument()
        contents.forEach {
            document.content(it)
            document.line("")
        }
        return document.build()
    }
}
