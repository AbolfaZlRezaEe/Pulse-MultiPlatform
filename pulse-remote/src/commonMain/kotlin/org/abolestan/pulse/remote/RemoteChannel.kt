package org.abolestan.pulse.remote

interface RemoteChannel {
    suspend fun read(): ByteArray?

    suspend fun write(data: ByteArray)

    fun close()
}
