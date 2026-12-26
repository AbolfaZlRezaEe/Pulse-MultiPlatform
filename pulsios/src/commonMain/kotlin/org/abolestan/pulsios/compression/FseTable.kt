package org.abolestan.pulsios.compression

internal class FseTable(
    stateCount: Int,
    frequencies: IntArray,
    first: Int,
    symbolCount: Int,
    private val extraBits: IntArray?,
    private val bases: IntArray?,
) {
    private val symbols = IntArray(stateCount)
    private val bitCounts = IntArray(stateCount)
    private val deltas = IntArray(stateCount)

    init {
        val leading = stateCount.countLeadingZeroBits()
        var entry = 0
        for (symbol in 0 until symbolCount) {
            val frequency = frequencies[first + symbol]
            if (frequency == 0) continue
            require(entry + frequency <= stateCount) { "Corrupted frequency table" }
            val bits = frequency.countLeadingZeroBits() - leading
            val threshold = ((2 * stateCount) shr bits) - frequency
            for (index in 0 until frequency) {
                val isWide = index < threshold
                symbols[entry] = symbol
                bitCounts[entry] = if (isWide) bits else bits - 1
                deltas[entry] = if (isWide) {
                    ((frequency + index) shl bits) - stateCount
                } else {
                    (index - threshold) shl (bits - 1)
                }
                entry++
            }
        }
    }

    fun symbol(state: Int): Int = symbols[state]

    fun nextState(
        state: Int,
        input: FseInput,
    ): Int = deltas[state] + input.pull(bitCounts[state])

    fun value(
        state: Int,
        input: FseInput,
    ): Int {
        val symbol = symbols[state]
        return checkNotNull(bases)[symbol] + input.pull(checkNotNull(extraBits)[symbol])
    }
}
