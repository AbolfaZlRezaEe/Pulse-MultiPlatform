package org.abolestan.pulsios.compression

internal class LzfseHeader(
    val size: Int,
    val literalCount: Int,
    val matchCount: Int,
    val literalPayloadSize: Int,
    val matchPayloadSize: Int,
    val literalBits: Int,
    val literalStates: IntArray,
    val matchBits: Int,
    val literalLengthState: Int,
    val matchLengthState: Int,
    val distanceState: Int,
    val frequencies: IntArray,
) {
    companion object {
        private const val V1_SIZE = 772
        private const val V1_FREQUENCIES = 50
        private const val V2_FREQUENCIES = 32
        private const val FREQUENCY_COUNT =
            LzfseFormat.LENGTH_SYMBOLS * 2 + LzfseFormat.DISTANCE_SYMBOLS + LzfseFormat.LITERAL_SYMBOLS
        private val frequencyBits = intArrayOf(
            2, 3, 2, 5, 2, 3, 2, 8, 2, 3, 2, 5, 2, 3, 2, 14,
            2, 3, 2, 5, 2, 3, 2, 8, 2, 3, 2, 5, 2, 3, 2, 14,
        )
        private val frequencyValues = intArrayOf(
            0, 2, 1, 4, 0, 3, 1, -1, 0, 2, 1, 5, 0, 3, 1, -1,
            0, 2, 1, 6, 0, 3, 1, -1, 0, 2, 1, 7, 0, 3, 1, -1,
        )

        fun readV1(
            source: ByteArray,
            offset: Int,
        ): LzfseHeader = LzfseHeader(
            size = V1_SIZE,
            literalCount = source.intLe(offset + 12),
            matchCount = source.intLe(offset + 16),
            literalPayloadSize = source.intLe(offset + 20),
            matchPayloadSize = source.intLe(offset + 24),
            literalBits = source.intLe(offset + 28),
            literalStates = IntArray(4) { source.shortLe(offset + 32 + it * 2) },
            matchBits = source.intLe(offset + 40),
            literalLengthState = source.shortLe(offset + 44),
            matchLengthState = source.shortLe(offset + 46),
            distanceState = source.shortLe(offset + 48),
            frequencies = IntArray(FREQUENCY_COUNT) { source.shortLe(offset + V1_FREQUENCIES + it * 2) },
        )

        fun readV2(
            source: ByteArray,
            offset: Int,
        ): LzfseHeader {
            val first = source.longLe(offset + 8)
            val second = source.longLe(offset + 16)
            val third = source.longLe(offset + 24)
            val size = field(third, 0, 32)
            return LzfseHeader(
                size = size,
                literalCount = field(first, 0, 20),
                matchCount = field(first, 40, 20),
                literalPayloadSize = field(first, 20, 20),
                matchPayloadSize = field(second, 40, 20),
                literalBits = field(first, 60, 3) - 7,
                literalStates = IntArray(4) { field(second, it * 10, 10) },
                matchBits = field(second, 60, 3) - 7,
                literalLengthState = field(third, 32, 10),
                matchLengthState = field(third, 42, 10),
                distanceState = field(third, 52, 10),
                frequencies = frequencies(source, offset + V2_FREQUENCIES, offset + size),
            )
        }

        private fun field(
            value: Long,
            offset: Int,
            count: Int,
        ): Int = ((value ushr offset) and ((1L shl count) - 1)).toInt()

        private fun frequencies(
            source: ByteArray,
            start: Int,
            end: Int,
        ): IntArray {
            val result = IntArray(FREQUENCY_COUNT)
            var accumulator = 0L
            var bits = 0
            var position = start
            if (start == end) return result
            for (index in result.indices) {
                while (position < end && bits <= 24) {
                    accumulator = accumulator or ((source[position++].toLong() and 0xff) shl bits)
                    bits += 8
                }
                val code = (accumulator and 31).toInt()
                val count = frequencyBits[code]
                require(count <= bits) { "Corrupted frequency table" }
                result[index] = when (count) {
                    8 -> 8 + ((accumulator ushr 4) and 0xf).toInt()
                    14 -> 24 + ((accumulator ushr 4) and 0x3ff).toInt()
                    else -> frequencyValues[code]
                }
                accumulator = accumulator ushr count
                bits -= count
            }
            return result
        }
    }
}
