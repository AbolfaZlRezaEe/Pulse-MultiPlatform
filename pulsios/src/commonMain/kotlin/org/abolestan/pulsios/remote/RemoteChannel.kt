package org.abolestan.pulsios.remote

interface RemoteChannel {
    suspend fun read(): ByteArray?

    suspend fun write(data: ByteArray)

    fun close()
}
