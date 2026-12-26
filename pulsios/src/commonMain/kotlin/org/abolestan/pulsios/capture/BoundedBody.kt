package org.abolestan.pulsios.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.abolestan.pulsios.InternalPulsiosApi

/** Used by the integrations to collect a body up to a size limit. Over it, only the size is kept. */
@InternalPulsiosApi
class BoundedBody(
    private val limit: Long,
) {
    private val last = MutableStateFlow<BodyChunk?>(null)

    val size: Long
        get() = last.value?.size ?: 0

    val isComplete: Boolean
        get() = size <= limit

    fun append(bytes: ByteArray) = last.update { previous ->
        val size = (previous?.size ?: 0) + bytes.size
        if (size > limit) {
            BodyChunk(
                previous = null,
                bytes = ByteArray(0),
                size = size,
            )
        } else {
            BodyChunk(
                previous = previous,
                bytes = bytes,
                size = size,
            )
        }
    }

    fun reset() {
        last.value = null
    }

    fun bytes(): ByteArray? {
        var chunk = last.value
        val size = chunk?.size ?: 0
        if (size > limit) return null
        val result = ByteArray(size.toInt())
        while (chunk != null) {
            chunk.bytes.copyInto(result, (chunk.size - chunk.bytes.size).toInt())
            chunk = chunk.previous
        }
        return result
    }
}
