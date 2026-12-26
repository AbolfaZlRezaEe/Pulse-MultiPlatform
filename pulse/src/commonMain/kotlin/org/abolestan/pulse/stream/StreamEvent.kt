package org.abolestan.pulse.stream

import org.abolestan.pulse.model.stream.StreamAttribute
import org.abolestan.pulse.model.stream.StreamDirection
import org.abolestan.pulse.model.stream.StreamEventKind

class StreamEvent(
    val kind: StreamEventKind,
    val direction: StreamDirection,
    val name: String = "",
    val payload: ByteArray = ByteArray(0),
    val size: Long = payload.size.toLong(),
    val isBinary: Boolean = false,
    val isTruncated: Boolean = false,
    val attributes: Map<StreamAttribute, String> = emptyMap(),
)
