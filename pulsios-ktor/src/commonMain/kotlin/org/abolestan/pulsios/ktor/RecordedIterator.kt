package org.abolestan.pulsios.ktor

import io.ktor.websocket.Frame
import kotlinx.coroutines.channels.ChannelIterator

internal class RecordedIterator(
    private val iterator: ChannelIterator<Frame>,
    private val socket: KtorSocket,
) : ChannelIterator<Frame> {
    override suspend fun hasNext(): Boolean {
        val hasNext = try {
            iterator.hasNext()
        } catch (cause: Throwable) {
            socket.finish(cause)
            throw cause
        }
        if (!hasNext) socket.finish(null)
        return hasNext
    }

    override fun next(): Frame = iterator.next().also(socket::received)
}
