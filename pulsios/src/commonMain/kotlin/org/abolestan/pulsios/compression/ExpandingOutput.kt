package org.abolestan.pulsios.compression

internal class ExpandingOutput(
    capacity: Int,
    private val limit: Int,
) {
    private var data = ByteArray(capacity)
    var size = 0
        private set

    fun append(
        source: ByteArray,
        offset: Int,
        count: Int,
    ) {
        require(offset >= 0 && offset + count <= source.size) { "Corrupted literals" }
        reserve(count)
        source.copyInto(data, size, offset, offset + count)
        size += count
    }

    fun repeat(
        distance: Int,
        count: Int,
    ) {
        if (count == 0) return
        require(distance in 1..size) { "Corrupted match distance" }
        reserve(count)
        if (distance >= count) {
            data.copyInto(data, size, size - distance, size - distance + count)
            size += count
        } else {
            repeat(count) {
                data[size] = data[size - distance]
                size++
            }
        }
    }

    fun toByteArray(): ByteArray = data.copyOf(size)

    private fun reserve(count: Int) {
        val required = size + count
        require(count >= 0 && required in size..limit) { "Decompressed data is too large" }
        if (required > data.size) data = data.copyOf(minOf(limit.toLong(), maxOf(required.toLong(), data.size * 2L)).toInt())
    }
}
