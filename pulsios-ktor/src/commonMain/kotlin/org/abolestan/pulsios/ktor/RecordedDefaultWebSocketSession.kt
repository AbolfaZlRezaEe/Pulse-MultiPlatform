package org.abolestan.pulsios.ktor

import io.ktor.websocket.Frame
import io.ktor.websocket.DefaultWebSocketSession
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel

internal class RecordedDefaultWebSocketSession(
    private val session: DefaultWebSocketSession,
    socket: KtorSocket,
) : DefaultWebSocketSession by session {
    override val incoming: ReceiveChannel<Frame> = RecordedIncoming(session.incoming, socket)
    override val outgoing: SendChannel<Frame> = RecordedOutgoing(session.outgoing, socket)

    override suspend fun send(frame: Frame) = outgoing.send(frame)
}
