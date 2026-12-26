package org.abolestan.pulsios.remote

/** An open connection to a server. */
interface RemoteChannel {
    suspend fun read(): ByteArray?

    suspend fun write(data: ByteArray)

    fun close()
}
