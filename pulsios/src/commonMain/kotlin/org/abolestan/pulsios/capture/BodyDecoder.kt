package org.abolestan.pulsios.capture

import okio.Buffer
import okio.GzipSource
import okio.use
import org.abolestan.pulsios.format.textOrNull

internal class BodyDecoder(
    private val limit: Long,
) {
    private companion object {
        const val CONTENT_ENCODING = "content-encoding"
        const val IDENTITY = "identity"
        const val GZIP = "gzip"
        const val GZIP_FIRST: Byte = 0x1f
        const val GZIP_SECOND: Byte = 0x8b.toByte()
        const val CHUNK_SIZE = 8_192L
    }

    fun decode(
        data: ByteArray?,
        headers: Map<String, String>,
    ): ByteArray? {
        if (data == null || data.isEmpty()) return data
        val encoding = headers.entries
            .firstOrNull { it.key.equals(CONTENT_ENCODING, ignoreCase = true) }
            ?.value.orEmpty().trim().lowercase()
        val isPacked = data.size > 1 && data[0] == GZIP_FIRST && data[1] == GZIP_SECOND
        return when {
            encoding.isEmpty() || encoding == IDENTITY -> data
            encoding == GZIP -> if (isPacked) unpacked(data) else data
            else -> data.takeIf { textOrNull(it) != null }
        }
    }

    private fun unpacked(data: ByteArray): ByteArray? {
        val output = Buffer()
        runCatching {
            GzipSource(Buffer().write(data)).use { source ->
                while (output.size <= limit && source.read(output, CHUNK_SIZE) != -1L) Unit
            }
        }
        return output.takeIf { it.size in 1..limit }?.readByteArray()
    }
}
