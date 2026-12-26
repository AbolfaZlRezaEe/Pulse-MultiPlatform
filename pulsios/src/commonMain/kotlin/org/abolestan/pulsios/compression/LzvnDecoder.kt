package org.abolestan.pulsios.compression

internal class LzvnDecoder(
    private val source: ByteArray,
    private var position: Int,
    private val output: ExpandingOutput,
) {
    private companion object {
        const val END_OF_STREAM = 0x06
        val NO_OPERATIONS = setOf(0x0e, 0x16)
        const val LARGE_LENGTH_BASE = 16
        const val MATCH_LENGTH_BASE = 3
    }

    private var distance = 0

    fun decode() {
        while (true) {
            val code = byte(position)
            when {
                code == END_OF_STREAM -> return
                code in NO_OPERATIONS -> position++
                code >= 0xf0 -> match(code)
                code in 0xe0..0xef -> literals(code)
                code in 0xa0..0xbf -> mediumDistance(code)
                code in 0x70..0x7f || code in 0xd0..0xdf -> error("Corrupted LZVN opcode")
                else -> literalsAndMatch(code)
            }
        }
    }

    private fun match(code: Int) {
        val length = if (code == 0xf0) byte(position + 1) + LARGE_LENGTH_BASE else code and 15
        position += if (code == 0xf0) 2 else 1
        output.repeat(distance, length)
    }

    private fun literals(code: Int) {
        val length = if (code == 0xe0) byte(position + 1) + LARGE_LENGTH_BASE else code and 15
        position += if (code == 0xe0) 2 else 1
        output.append(source, position, length)
        position += length
    }

    private fun mediumDistance(code: Int) {
        val rest = source.shortLe(position + 1)
        distance = rest ushr 2
        position += 3
        copy(
            literalLength = (code ushr 3) and 3,
            matchLength = ((code and 7) shl 2 or (rest and 3)) + MATCH_LENGTH_BASE,
        )
    }

    private fun literalsAndMatch(code: Int) {
        when (code and 7) {
            6 -> {
                require(code >= 0x40) { "Corrupted LZVN opcode" }
                position++
            }
            7 -> {
                distance = source.shortLe(position + 1)
                position += 3
            }
            else -> {
                distance = (code and 7) shl 8 or byte(position + 1)
                position += 2
            }
        }
        copy(
            literalLength = code ushr 6,
            matchLength = ((code ushr 3) and 7) + MATCH_LENGTH_BASE,
        )
    }

    private fun copy(
        literalLength: Int,
        matchLength: Int,
    ) {
        output.append(source, position, literalLength)
        position += literalLength
        output.repeat(distance, matchLength)
    }

    private fun byte(index: Int): Int = source[index].toInt() and 0xff
}
