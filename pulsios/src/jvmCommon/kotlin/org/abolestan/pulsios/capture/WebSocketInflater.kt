package org.abolestan.pulsios.capture

import java.util.zip.Inflater

internal class WebSocketInflater(
    private val isContextKept: Boolean,
) {
    private companion object {
        const val BUFFER_SIZE = 8_192
        val MESSAGE_TAIL = byteArrayOf(0, 0, -1, -1)
    }

    private val inflater = Inflater(true)
    private val output = ByteArray(BUFFER_SIZE)

    fun inflate(
        input: ByteArray,
        onOutput: (ByteArray, Int) -> Unit,
    ) {
        inflater.setInput(input)
        while (true) {
            val count = inflater.inflate(output)
            if (count == 0) return
            onOutput(output, count)
        }
    }

    fun finish(onOutput: (ByteArray, Int) -> Unit) {
        inflate(MESSAGE_TAIL, onOutput)
        if (!isContextKept || inflater.finished()) inflater.reset()
    }
}
