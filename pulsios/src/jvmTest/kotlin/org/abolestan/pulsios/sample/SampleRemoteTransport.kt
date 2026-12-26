package org.abolestan.pulsios.sample

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.abolestan.pulsios.remote.RemoteChannel
import org.abolestan.pulsios.remote.RemoteServer
import org.abolestan.pulsios.remote.RemoteTransport

internal object SampleRemoteTransport : RemoteTransport {
    override fun browse(): Flow<List<RemoteServer>> = MutableStateFlow(
        listOf(
            RemoteServer("MacBook Pro", isProtected = true),
            RemoteServer("Mac Studio"),
        ),
    )

    override suspend fun connect(
        server: RemoteServer,
        key: ByteArray?,
    ): RemoteChannel = SampleRemoteChannel()
}
