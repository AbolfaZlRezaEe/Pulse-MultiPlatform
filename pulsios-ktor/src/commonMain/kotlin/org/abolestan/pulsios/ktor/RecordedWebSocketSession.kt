package org.abolestan.pulsios.ktor

import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel

internal class RecordedWebSocketSession(
    private val session: WebSocketSession,
    socket: KtorSocket,
) : WebSocketSession by session {
    override val incoming: ReceiveChannel<Frame> = RecordedIncoming(session.incoming, socket)
    override val outgoing: SendChannel<Frame> = RecordedOutgoing(session.outgoing, socket)

    override suspend fun send(frame: Frame) = outgoing.send(frame)
}
