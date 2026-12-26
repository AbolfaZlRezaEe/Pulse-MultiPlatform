package org.abolestan.pulse.sample

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.abolestan.pulse.remote.RemoteChannel
import org.abolestan.pulse.remote.RemoteServer
import org.abolestan.pulse.remote.RemoteTransport

object SampleRemoteTransport : RemoteTransport {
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
