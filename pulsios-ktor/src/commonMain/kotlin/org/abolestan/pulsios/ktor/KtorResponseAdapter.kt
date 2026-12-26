package org.abolestan.pulsios.ktor

import io.ktor.client.request.ResponseAdapter
import io.ktor.client.request.HttpRequestData
import io.ktor.http.Headers
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.job
import kotlin.coroutines.CoroutineContext

@OptIn(InternalAPI::class)
internal class KtorResponseAdapter(
    val delegate: ResponseAdapter,
    private val exchange: KtorExchange,
) : ResponseAdapter {
    override fun adapt(
        data: HttpRequestData,
        status: HttpStatusCode,
        headers: Headers,
        responseBody: ByteReadChannel,
        outgoingContent: OutgoingContent,
        callContext: CoroutineContext,
    ): Any? {
        val body = if (exchange.isOwner) {
            exchange.adapted(
                status = status,
                headers = headers,
                content = responseBody,
                job = callContext.job,
            )
        } else {
            responseBody
        }
        return delegate.adapt(data, status, headers, body, outgoingContent, callContext)
    }
}
