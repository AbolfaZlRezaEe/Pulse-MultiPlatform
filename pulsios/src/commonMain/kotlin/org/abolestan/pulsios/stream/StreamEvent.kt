package org.abolestan.pulsios.stream

import org.abolestan.pulsios.InternalPulsiosApi
import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind

/** A stream event before it is stored. */
@InternalPulsiosApi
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
