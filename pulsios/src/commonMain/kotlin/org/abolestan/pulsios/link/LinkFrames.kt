package org.abolestan.pulsios.link

import kotlinx.coroutines.withTimeout
import okio.Buffer
import org.abolestan.pulsios.remote.RemoteChannel

internal class LinkFrames(
    private val channel: RemoteChannel,
) {
    private companion object {
        const val HEADER_SIZE = 4L
    }

    private val buffer = Buffer()

    suspend fun read(
        limit: Int,
        silenceMillis: Long? = null,
    ): ByteArray {
        fill(HEADER_SIZE, silenceMillis)
        val size = buffer.readInt()
        if (size !in 1..limit) throw LinkException("Unsupported frame size")
        fill(size.toLong(), silenceMillis)
        return buffer.readByteArray(size.toLong())
    }

    suspend fun write(frame: ByteArray) {
        channel.write(Buffer().writeInt(frame.size).write(frame).readByteArray())
    }

    fun close() = channel.close()

    private suspend fun fill(
        count: Long,
        silenceMillis: Long?,
    ) {
        while (buffer.size < count) {
            val data = if (silenceMillis == null) channel.read() else withTimeout(silenceMillis) { channel.read() }
            buffer.write(data ?: throw LinkException("Connection closed"))
        }
    }
}
