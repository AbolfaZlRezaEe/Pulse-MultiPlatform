package org.abolestan.pulsios.compression

internal class FseInput(
    private val source: ByteArray,
    end: Int,
    unusedBits: Int,
) {
    private var position = end
    private var accumulator = 0L
    private var bits = 0

    init {
        load(if (unusedBits == 0) 7 else 8)
        bits += unusedBits
    }

    fun refill() = load((Long.SIZE_BITS - 1 - bits) / Byte.SIZE_BITS)

    fun pull(count: Int): Int {
        if (count == 0) return 0
        bits -= count
        require(bits >= 0) { "Corrupted bit stream" }
        val result = accumulator ushr bits
        accumulator = accumulator and ((1L shl bits) - 1)
        return result.toInt()
    }

    private fun load(count: Int) {
        repeat(count) {
            if (position == 0) return
            accumulator = (accumulator shl Byte.SIZE_BITS) or (source[--position].toLong() and 0xff)
            bits += Byte.SIZE_BITS
        }
    }
}
