package org.abolestan.pulsios.link

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.abolestan.pulsios.remote.RemoteChannel
import org.abolestan.pulsios.remote.RemoteServer
import org.abolestan.pulsios.remote.RemoteTransport
import org.abolestan.pulsios.remote.SocketRemoteChannel

internal class LoopbackTransport : RemoteTransport {
    override fun browse(): Flow<List<RemoteServer>> = flowOf(emptyList())

    override suspend fun connect(
        server: RemoteServer,
        key: ByteArray?,
    ): RemoteChannel = SocketRemoteChannel.connect(server, key)
}
