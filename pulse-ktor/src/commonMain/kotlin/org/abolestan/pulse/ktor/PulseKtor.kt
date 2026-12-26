package org.abolestan.pulse.ktor

import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.statement.HttpResponseContainer
import io.ktor.client.statement.HttpResponsePipeline
import io.ktor.websocket.WebSocketSession

val PulseKtor: ClientPlugin<Unit> = createClientPlugin("PulseKtor") {
    val capture = KtorCapture(client)
    on(Send) { request -> capture.send(this, request) }
    client.responsePipeline.intercept(HttpResponsePipeline.Parse) { (info, body) ->
        val socket = context.attributes.getOrNull(KtorCapture.SOCKET) ?: return@intercept
        if (body is WebSocketSession) proceedWith(HttpResponseContainer(info, socket.wrap(body)))
    }
}
