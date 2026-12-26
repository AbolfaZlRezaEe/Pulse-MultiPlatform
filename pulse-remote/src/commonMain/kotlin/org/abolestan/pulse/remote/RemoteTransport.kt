package org.abolestan.pulse.remote

import kotlinx.coroutines.flow.Flow

interface RemoteTransport {
    fun browse(): Flow<List<RemoteServer>>

    suspend fun connect(
        server: RemoteServer,
        key: ByteArray?,
    ): RemoteChannel
}
