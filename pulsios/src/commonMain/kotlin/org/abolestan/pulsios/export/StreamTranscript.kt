package org.abolestan.pulsios.export

import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.format.formatBody
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatTimestamp
import org.abolestan.pulsios.format.hexDump
import org.abolestan.pulsios.model.stream.StreamEventRecord
import kotlin.io.encoding.Base64

private const val SEPARATOR = " · "

internal fun streamTranscript(events: List<StreamEventRecord>): StyledContent {
    val document = TextDocument()
    events.forEachIndexed { index, event ->
        if (index > 0) document.line("")
        document.secondary(streamEventHeader(event))
        streamPayload(event)?.let(document::content)
    }
    return document.build()
}

internal fun streamEventHeader(event: StreamEventRecord): String = listOfNotNull(
    "${formatTimestamp(event.createdAt)} ${event.direction.symbol} ${event.title}",
    event.kind.title.takeIf { event.name.isNotEmpty() },
    streamAttributes(event).ifEmpty { null },
    formatBytes(event.size).takeIf { event.size > 0 },
).joinToString(SEPARATOR)

internal fun streamAttributes(event: StreamEventRecord): String =
    event.attributes.entries.joinToString(SEPARATOR) { "${it.key.title}: ${it.value}" }

internal fun streamPayload(event: StreamEventRecord): StyledContent? = when {
    event.binary != null -> hexDump(Base64.decode(event.binary))
    event.text.isEmpty() -> null
    else -> formatBody(event.text.encodeToByteArray(), null)
}
