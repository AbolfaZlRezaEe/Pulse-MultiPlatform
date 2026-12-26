package org.abolestan.pulsios.ktor

import io.ktor.client.HttpClient
import io.ktor.client.call.HttpClientCall
import io.ktor.client.plugins.api.ClientHook
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.HttpSendPipeline

internal object SendAttempt : ClientHook<suspend (HttpRequestBuilder, suspend () -> HttpClientCall) -> HttpClientCall> {
    override fun install(
        client: HttpClient,
        handler: suspend (HttpRequestBuilder, suspend () -> HttpClientCall) -> HttpClientCall,
    ) {
        client.sendPipeline.intercept(HttpSendPipeline.Before) {
            val call = handler(context) { proceedWith(context.body) as HttpClientCall }
            proceedWith(call)
        }
    }
}
