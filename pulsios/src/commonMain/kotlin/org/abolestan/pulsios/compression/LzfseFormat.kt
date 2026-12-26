package org.abolestan.pulsios.compression

internal object LzfseFormat {
    const val END_OF_STREAM = 0x24787662
    const val UNCOMPRESSED = 0x2d787662
    const val COMPRESSED_V1 = 0x31787662
    const val COMPRESSED_V2 = 0x32787662
    const val COMPRESSED_LZVN = 0x6e787662

    const val LENGTH_SYMBOLS = 20
    const val DISTANCE_SYMBOLS = 64
    const val LITERAL_SYMBOLS = 256
    const val LENGTH_STATES = 64
    const val DISTANCE_STATES = 256
    const val LITERAL_STATES = 1024

    val literalLengthBits = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 3, 5, 8)
    val literalLengthBases = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 20, 28, 60)
    val matchLengthBits = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 5, 8, 11)
    val matchLengthBases = intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 24, 56, 312)
    val distanceBits = IntArray(DISTANCE_SYMBOLS) { it / 4 }
    val distanceBases = IntArray(DISTANCE_SYMBOLS).also { bases ->
        for (symbol in 1 until DISTANCE_SYMBOLS) bases[symbol] = bases[symbol - 1] + (1 shl distanceBits[symbol - 1])
    }
}
