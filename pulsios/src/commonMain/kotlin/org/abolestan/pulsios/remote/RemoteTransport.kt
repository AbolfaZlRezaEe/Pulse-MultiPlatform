package org.abolestan.pulsios.remote

import kotlinx.coroutines.flow.Flow

/** Platform networking to find and reach servers. */
internal interface RemoteTransport {
    fun browse(): Flow<List<RemoteServer>>

    suspend fun connect(
        server: RemoteServer,
        key: ByteArray?,
    ): RemoteChannel
}
