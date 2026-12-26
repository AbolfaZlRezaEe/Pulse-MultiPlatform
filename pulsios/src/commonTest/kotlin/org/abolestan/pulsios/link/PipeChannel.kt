package org.abolestan.pulsios.link

import kotlinx.coroutines.channels.Channel
import org.abolestan.pulsios.remote.RemoteChannel

internal class PipeChannel(
    private val incoming: Channel<ByteArray>,
    private val outgoing: Channel<ByteArray>,
) : RemoteChannel {
    var transform: (ByteArray) -> List<ByteArray> = { listOf(it) }

    override suspend fun read(): ByteArray? = incoming.receiveCatching().getOrNull()

    override suspend fun write(data: ByteArray) {
        transform(data).forEach { outgoing.send(it) }
    }

    override fun close() {
        outgoing.close()
        incoming.close()
    }
}
