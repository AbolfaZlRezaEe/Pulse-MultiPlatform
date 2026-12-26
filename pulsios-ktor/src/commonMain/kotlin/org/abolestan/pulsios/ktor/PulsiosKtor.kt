package org.abolestan.pulsios.ktor

import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.statement.HttpResponseContainer
import io.ktor.client.statement.HttpResponsePipeline
import io.ktor.websocket.WebSocketSession
import org.abolestan.pulsios.Pulsios

/**
 * A Ktor client plugin that records requests, responses, headers, bodies, errors, cancellation, timing, server sent
 * events and WebSocket frames, with any engine on Android, desktop and iOS. Installing it starts Pulsios.
 *
 * ```kotlin
 * val client = HttpClient(engine) {
 *     install(PulsiosKtor)
 * }
 * ```
 *
 * Every redirect and retry is its own entry. Bodies are streamed through, not buffered; a body over 8 MB is delivered
 * but not stored. Sensitive values are redacted, see `Pulsios.redactionRules`.
 *
 * On the OkHttp engine with `addPulsios()`, and on the Darwin engine with `IosUrlSessionCapture`, the lower layer records
 * the call with its connection details, and the plugin stays out of the way. A minified build that uses both on OkHttp
 * needs `-keepnames class io.ktor.client.engine.okhttp.OkHttpEngine`, or calls are recorded twice.
 *
 * Not recorded: connection details such as DNS and TLS, and WebSocket frames read with `select` and `onReceive` on a raw
 * session.
 *
 * Use `pulsios-ktor-noop` in release builds.
 */
val PulsiosKtor: ClientPlugin<Unit> = createClientPlugin("PulsiosKtor") {
    Pulsios.start()
    val capture = KtorCapture(client)
    on(SendAttempt, capture::send)
    client.responsePipeline.intercept(HttpResponsePipeline.Parse) { (info, body) ->
        val socket = context.attributes.getOrNull(KtorCapture.SOCKET) ?: return@intercept
        if (body is WebSocketSession) proceedWith(HttpResponseContainer(info, socket.wrap(body)))
    }
}
