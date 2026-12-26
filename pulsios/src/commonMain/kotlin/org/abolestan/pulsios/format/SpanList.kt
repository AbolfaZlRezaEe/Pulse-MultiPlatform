package org.abolestan.pulsios.format

internal class SpanList : AbstractList<TextSpan>() {
    private companion object {
        const val INITIAL_CAPACITY = 64
        const val KIND_BITS = 4
        const val KIND_MASK = (1 shl KIND_BITS) - 1
    }

    private var starts = IntArray(INITIAL_CAPACITY)
    private var lengths = IntArray(INITIAL_CAPACITY)
    override var size = 0
        private set

    override fun get(index: Int): TextSpan {
        if (index !in 0 until size) throw IndexOutOfBoundsException()
        return TextSpan(start(index), end(index), kind(index))
    }

    fun start(index: Int): Int = starts[index]

    fun end(index: Int): Int = starts[index] + (lengths[index] ushr KIND_BITS)

    fun kind(index: Int): TokenKind = TokenKind.entries[lengths[index] and KIND_MASK]

    fun add(
        start: Int,
        end: Int,
        kind: TokenKind,
    ) {
        if (size == starts.size) {
            starts = starts.copyOf(size * 2)
            lengths = lengths.copyOf(size * 2)
        }
        starts[size] = start
        lengths[size] = ((end - start) shl KIND_BITS) or kind.ordinal
        size++
    }

    fun addAll(
        other: SpanList,
        offset: Int,
    ) {
        for (index in 0 until other.size) add(other.start(index) + offset, other.end(index) + offset, other.kind(index))
    }

    fun removeAfter(textLength: Int) {
        while (size > 0 && end(size - 1) > textLength) size--
    }
}
