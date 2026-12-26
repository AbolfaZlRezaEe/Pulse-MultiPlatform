package org.abolestan.pulsios.ktor

import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.statement.HttpResponseContainer
import io.ktor.client.statement.HttpResponsePipeline
import io.ktor.websocket.WebSocketSession
import org.abolestan.pulsios.Pulsios

val PulsiosKtor: ClientPlugin<Unit> = createClientPlugin("PulsiosKtor") {
    Pulsios.start()
    val capture = KtorCapture(client)
    on(SendAttempt, capture::send)
    client.responsePipeline.intercept(HttpResponsePipeline.Parse) { (info, body) ->
        val socket = context.attributes.getOrNull(KtorCapture.SOCKET) ?: return@intercept
        if (body is WebSocketSession) proceedWith(HttpResponseContainer(info, socket.wrap(body)))
    }
}
