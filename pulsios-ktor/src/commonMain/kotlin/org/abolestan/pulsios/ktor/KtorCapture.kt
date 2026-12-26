package org.abolestan.pulsios.ktor

import io.ktor.client.HttpClient
import io.ktor.client.call.HttpClientCall
import io.ktor.client.call.replaceResponse
import io.ktor.client.plugins.isSaved
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.ResponseAdapterAttributeKey
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.isWebsocket
import io.ktor.util.AttributeKey
import io.ktor.utils.io.InternalAPI
import io.ktor.utils.io.discard
import kotlinx.coroutines.job
import org.abolestan.pulsios.Pulsios
import org.abolestan.pulsios.model.TaskType

@OptIn(InternalAPI::class)
internal class KtorCapture(
    private val client: HttpClient,
) {
    companion object {
        val SOCKET = AttributeKey<KtorSocket>("PulsiosSocket")
        private val CAPTURING_ENGINES = setOf("OkHttpEngine", "DarwinClientEngine")
        private const val MULTIPART = "multipart"
    }

    suspend fun send(
        request: HttpRequestBuilder,
        proceed: suspend () -> HttpClientCall,
    ): HttpClientCall {
        Pulsios.start()
        if (!Pulsios.isStarted) return proceed()
        request.attributes.remove(SOCKET)
        val exchange = exchange(request)
        return try {
            val call = proceed()
            if (exchange.isOwner) record(call, request, exchange) else call
        } catch (cause: Throwable) {
            if (exchange.isOwner) exchange.finish(cause)
            throw cause
        }
    }

    private fun exchange(request: HttpRequestBuilder): KtorExchange {
        val original = (request.body as? OutgoingContent)?.let(::unwrapped)
        val isWebSocket = request.url.protocol.isWebsocket()
        val isUpload = original?.contentType?.contentType == MULTIPART
        val exchange = KtorExchange(
            request = request,
            content = original,
            taskType = when {
                isWebSocket -> TaskType.WEB_SOCKET
                isUpload -> TaskType.UPLOAD
                else -> TaskType.DATA
            },
            isShared = client.engine::class.simpleName in CAPTURING_ENGINES,
        )
        if (original != null) {
            val recorded = recorded(original, exchange)
            if (recorded !== request.body) request.setBody(recorded)
        }
        request.attributes.getOrNull(ResponseAdapterAttributeKey)?.let { adapter ->
            val delegate = (adapter as? KtorResponseAdapter)?.delegate ?: adapter
            request.attributes.put(ResponseAdapterAttributeKey, KtorResponseAdapter(delegate, exchange))
        }
        return exchange
    }

    private fun unwrapped(content: OutgoingContent): OutgoingContent = when (content) {
        is RecordedContent -> content.delegate
        is OutgoingContent.ContentWrapper -> content.copy(unwrapped(content.delegate()))
        else -> content
    }

    private fun recorded(
        content: OutgoingContent,
        exchange: KtorExchange,
    ): OutgoingContent = when (content) {
        is OutgoingContent.ByteArrayContent -> content.also { exchange.sent(it.bytes()) }
        is OutgoingContent.ReadChannelContent, is OutgoingContent.WriteChannelContent ->
            RecordedContent(content, exchange)
        is OutgoingContent.ContentWrapper -> content.copy(recorded(content.delegate(), exchange))
        else -> content
    }

    private suspend fun record(
        call: HttpClientCall,
        request: HttpRequestBuilder,
        exchange: KtorExchange,
    ): HttpClientCall {
        val response = call.response
        exchange.responded(response.status, response.headers, response.version)
        if (request.url.protocol.isWebsocket() && response.status == HttpStatusCode.SwitchingProtocols) {
            call.attributes.put(SOCKET, exchange.socket(response.coroutineContext.job))
            return call
        }
        if (exchange.isAdapted) return call
        val channel = exchange.body(response.rawContent)
        if (response.isSaved) {
            val failure = runCatching { channel.discard() }.exceptionOrNull()
            exchange.finish(failure)
            return call
        }
        response.coroutineContext.job.invokeOnCompletion(channel::abandoned)
        return call.replaceResponse { channel }
    }
}
