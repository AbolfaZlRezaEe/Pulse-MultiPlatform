package org.abolestan.pulsios.capture

import okio.Buffer

internal class BodyCapture(
    private val limit: Long,
) {
    private val captured = Buffer()

    @Volatile
    var size = 0L
        private set

    @Synchronized
    fun append(
        source: Buffer,
        offset: Long,
        byteCount: Long,
    ) {
        size += byteCount
        if (size > limit) {
            captured.clear()
            return
        }
        source.readUnsafe().use { cursor ->
            var remaining = byteCount
            var available = cursor.seek(offset)
            while (remaining > 0 && available > 0) {
                val count = minOf(remaining, available.toLong()).toInt()
                captured.write(cursor.data!!, cursor.start, count)
                remaining -= count
                available = if (remaining > 0) cursor.next() else 0
            }
        }
    }

    @Synchronized
    fun reset() {
        size = 0
        captured.clear()
    }

    @Synchronized
    fun bytes(): ByteArray? = if (size > limit) null else captured.readByteArray()
}
