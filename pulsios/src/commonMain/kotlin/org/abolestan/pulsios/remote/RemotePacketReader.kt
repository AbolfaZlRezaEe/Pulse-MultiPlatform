package org.abolestan.pulsios.remote

import okio.Buffer
import org.abolestan.pulsios.compression.LzfseDecoder

internal class RemotePacketReader {
    private companion object {
        const val HEADER_SIZE = 5L
        const val SIZE_LIMIT = 64 * 1_048_576
    }

    private val buffer = Buffer()
    private val decoder = LzfseDecoder(SIZE_LIMIT)

    fun append(data: ByteArray) {
        buffer.write(data)
    }

    fun next(): RemotePacket? {
        if (buffer.size < HEADER_SIZE) return null
        val header = buffer.peek()
        val code = header.readByte().toInt() and 0xff
        val size = header.readInt()
        require(size in 0..SIZE_LIMIT) { "Unsupported packet size" }
        if (buffer.size < HEADER_SIZE + size) return null
        buffer.skip(HEADER_SIZE)
        return RemotePacket(
            code = code,
            body = decoder.decode(buffer.readByteArray(size.toLong())),
        )
    }
}
