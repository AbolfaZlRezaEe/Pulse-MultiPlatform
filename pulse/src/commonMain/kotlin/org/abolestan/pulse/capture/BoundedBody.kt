package org.abolestan.pulse.capture

class BoundedBody(
    private val limit: Long,
) {
    private val chunks = mutableListOf<ByteArray>()

    var size = 0L
        private set

    fun append(bytes: ByteArray) {
        size += bytes.size
        if (size > limit) {
            chunks.clear()
        } else {
            chunks.add(bytes)
        }
    }

    fun reset() {
        size = 0
        chunks.clear()
    }

    fun bytes(): ByteArray? {
        if (size > limit) return null
        val result = ByteArray(size.toInt())
        var offset = 0
        chunks.forEach { chunk ->
            chunk.copyInto(result, offset)
            offset += chunk.size
        }
        return result
    }
}
