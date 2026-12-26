package org.abolestan.pulsios.ktor

import io.ktor.websocket.Frame
import kotlinx.coroutines.channels.ChannelResult
import kotlinx.coroutines.channels.SendChannel

internal class RecordedOutgoing(
    private val channel: SendChannel<Frame>,
    private val socket: KtorSocket,
) : SendChannel<Frame> by channel {
    override suspend fun send(element: Frame) {
        channel.send(element)
        socket.sent(element)
    }

    override fun trySend(element: Frame): ChannelResult<Unit> = channel.trySend(element).also { result ->
        if (result.isSuccess) socket.sent(element)
    }
}
