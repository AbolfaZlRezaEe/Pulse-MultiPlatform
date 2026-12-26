package org.abolestan.pulsios.compression

internal class LzfseDecoder(
    private val sizeLimit: Int = DEFAULT_SIZE_LIMIT,
) {
    private companion object {
        const val DEFAULT_SIZE_LIMIT = 512 * 1_048_576
        const val INITIAL_RATIO = 4
        const val INITIAL_CAPACITY_LIMIT = 16 * 1_048_576
        const val UNCOMPRESSED_HEADER_SIZE = 8
        const val LZVN_HEADER_SIZE = 12
        const val LITERAL_LIMIT = 40_000
    }

    fun decode(source: ByteArray): ByteArray {
        val capacity = minOf(source.size.toLong() * INITIAL_RATIO, INITIAL_CAPACITY_LIMIT.toLong()).toInt()
        val output = ExpandingOutput(capacity = minOf(capacity, sizeLimit), limit = sizeLimit)
        var position = 0
        while (position + Int.SIZE_BYTES <= source.size) {
            position = when (source.intLe(position)) {
                LzfseFormat.END_OF_STREAM -> return output.toByteArray()
                LzfseFormat.UNCOMPRESSED -> {
                    val size = source.intLe(position + 4)
                    output.append(source, position + UNCOMPRESSED_HEADER_SIZE, size)
                    position + UNCOMPRESSED_HEADER_SIZE + size
                }
                LzfseFormat.COMPRESSED_LZVN -> {
                    LzvnDecoder(source, position + LZVN_HEADER_SIZE, output).decode()
                    position + LZVN_HEADER_SIZE + source.intLe(position + 8)
                }
                LzfseFormat.COMPRESSED_V1 -> block(source, position, LzfseHeader.readV1(source, position), output)
                LzfseFormat.COMPRESSED_V2 -> block(source, position, LzfseHeader.readV2(source, position), output)
                else -> error("Unsupported LZFSE block")
            }
            require(position > 0) { "Corrupted LZFSE block" }
        }
        error("Truncated LZFSE data")
    }

    private fun block(
        source: ByteArray,
        position: Int,
        header: LzfseHeader,
        output: ExpandingOutput,
    ): Int {
        val literalsEnd = position + header.size + header.literalPayloadSize
        val end = literalsEnd + header.matchPayloadSize
        require(literalsEnd in position..end && end <= source.size) { "Truncated LZFSE data" }
        val literals = literals(source, literalsEnd, header)
        matches(source, end, header, literals, output)
        return end
    }

    private fun literals(
        source: ByteArray,
        end: Int,
        header: LzfseHeader,
    ): ByteArray {
        require(header.literalCount in 0..LITERAL_LIMIT) { "Corrupted LZFSE header" }
        val table = FseTable(
            stateCount = LzfseFormat.LITERAL_STATES,
            frequencies = header.frequencies,
            first = LzfseFormat.LENGTH_SYMBOLS * 2 + LzfseFormat.DISTANCE_SYMBOLS,
            symbolCount = LzfseFormat.LITERAL_SYMBOLS,
            extraBits = null,
            bases = null,
        )
        val literals = ByteArray(header.literalCount + 3)
        if (header.literalCount == 0) return literals
        val input = FseInput(source, end, header.literalBits)
        val states = header.literalStates.copyOf()
        for (index in 0 until header.literalCount step states.size) {
            input.refill()
            for (stream in states.indices) {
                literals[index + stream] = table.symbol(states[stream]).toByte()
                states[stream] = table.nextState(states[stream], input)
            }
        }
        return literals
    }

    private fun matches(
        source: ByteArray,
        end: Int,
        header: LzfseHeader,
        literals: ByteArray,
        output: ExpandingOutput,
    ) {
        val literalLengths = FseTable(
            stateCount = LzfseFormat.LENGTH_STATES,
            frequencies = header.frequencies,
            first = 0,
            symbolCount = LzfseFormat.LENGTH_SYMBOLS,
            extraBits = LzfseFormat.literalLengthBits,
            bases = LzfseFormat.literalLengthBases,
        )
        val matchLengths = FseTable(
            stateCount = LzfseFormat.LENGTH_STATES,
            frequencies = header.frequencies,
            first = LzfseFormat.LENGTH_SYMBOLS,
            symbolCount = LzfseFormat.LENGTH_SYMBOLS,
            extraBits = LzfseFormat.matchLengthBits,
            bases = LzfseFormat.matchLengthBases,
        )
        val distances = FseTable(
            stateCount = LzfseFormat.DISTANCE_STATES,
            frequencies = header.frequencies,
            first = LzfseFormat.LENGTH_SYMBOLS * 2,
            symbolCount = LzfseFormat.DISTANCE_SYMBOLS,
            extraBits = LzfseFormat.distanceBits,
            bases = LzfseFormat.distanceBases,
        )
        val input = FseInput(source, end, header.matchBits)
        var literalState = header.literalLengthState
        var matchState = header.matchLengthState
        var distanceState = header.distanceState
        var literal = 0
        var distance = 0
        repeat(header.matchCount) {
            input.refill()
            val literalStateBits = literalLengths.nextState(literalState, input)
            val literalLength = literalLengths.value(literalState, input)
            literalState = literalStateBits
            val matchStateBits = matchLengths.nextState(matchState, input)
            val matchLength = matchLengths.value(matchState, input)
            matchState = matchStateBits
            val distanceStateBits = distances.nextState(distanceState, input)
            val newDistance = distances.value(distanceState, input)
            distanceState = distanceStateBits
            if (newDistance != 0) distance = newDistance
            output.append(literals, literal, literalLength)
            literal += literalLength
            output.repeat(distance, matchLength)
        }
    }
}
