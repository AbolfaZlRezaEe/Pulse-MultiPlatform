package org.abolestan.pulsios.remote

import kotlinx.coroutines.flow.Flow

interface RemoteTransport {
    fun browse(): Flow<List<RemoteServer>>

    suspend fun connect(
        server: RemoteServer,
        key: ByteArray?,
    ): RemoteChannel
}
