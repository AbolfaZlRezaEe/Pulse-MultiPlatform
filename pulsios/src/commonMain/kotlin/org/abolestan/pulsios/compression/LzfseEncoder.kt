package org.abolestan.pulsios.compression

import okio.Buffer

internal class LzfseEncoder {
    fun encode(data: ByteArray): ByteArray {
        val output = Buffer()
        if (data.isNotEmpty()) {
            output.writeIntLe(LzfseFormat.UNCOMPRESSED)
            output.writeIntLe(data.size)
            output.write(data)
        }
        output.writeIntLe(LzfseFormat.END_OF_STREAM)
        return output.readByteArray()
    }
}
