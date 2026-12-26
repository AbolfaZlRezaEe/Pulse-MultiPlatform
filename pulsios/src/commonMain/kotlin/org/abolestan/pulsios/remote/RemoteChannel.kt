package org.abolestan.pulsios.remote

/** An open connection to a server. */
internal interface RemoteChannel {
    suspend fun read(): ByteArray?

    suspend fun write(data: ByteArray)

    fun close()
}
