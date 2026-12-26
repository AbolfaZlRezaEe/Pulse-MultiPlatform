package org.abolestan.pulse.capture

internal class BodyChunk(
    val previous: BodyChunk?,
    val bytes: ByteArray,
    val size: Long,
)
