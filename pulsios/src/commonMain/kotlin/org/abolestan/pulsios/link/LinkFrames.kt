package org.abolestan.pulsios.link

import okio.Buffer
import org.abolestan.pulsios.remote.RemoteChannel

internal class LinkFrames(
    private val channel: RemoteChannel,
) {
    private companion object {
        const val HEADER_SIZE = 4L
    }

    private val buffer = Buffer()

    suspend fun read(limit: Int): ByteArray {
        fill(HEADER_SIZE)
        val size = buffer.readInt()
        if (size !in 1..limit) throw LinkException("Unsupported frame size")
        fill(size.toLong())
        return buffer.readByteArray(size.toLong())
    }

    suspend fun write(frame: ByteArray) {
        channel.write(Buffer().writeInt(frame.size).write(frame).readByteArray())
    }

    fun close() = channel.close()

    private suspend fun fill(count: Long) {
        while (buffer.size < count) buffer.write(channel.read() ?: throw LinkException("Connection closed"))
    }
}
