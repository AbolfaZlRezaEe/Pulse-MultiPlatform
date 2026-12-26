package org.abolestan.pulsios.capture

internal class BodyChunk(
    val previous: BodyChunk?,
    val bytes: ByteArray,
    val size: Long,
)
