package org.abolestan.pulsios.ktor

import io.ktor.websocket.Frame
import kotlinx.coroutines.channels.ChannelResult
import kotlinx.coroutines.channels.ReceiveChannel

internal class RecordedIncoming(
    private val channel: ReceiveChannel<Frame>,
    private val socket: KtorSocket,
) : ReceiveChannel<Frame> by channel {
    override suspend fun receive(): Frame = channel.receive().also(socket::received)

    override suspend fun receiveCatching(): ChannelResult<Frame> = channel.receiveCatching().also(::recorded)

    override fun tryReceive(): ChannelResult<Frame> = channel.tryReceive().also { result ->
        result.getOrNull()?.let(socket::received)
    }

    override fun iterator() = RecordedIterator(channel.iterator(), socket)

    private fun recorded(result: ChannelResult<Frame>) {
        result.getOrNull()?.let(socket::received)
        if (result.isClosed) socket.finish(result.exceptionOrNull())
    }
}
