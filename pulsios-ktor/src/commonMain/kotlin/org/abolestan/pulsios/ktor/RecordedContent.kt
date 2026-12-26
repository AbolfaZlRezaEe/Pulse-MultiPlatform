package org.abolestan.pulsios.ktor

import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.util.AttributeKey
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.cancel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import io.ktor.utils.io.writer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope

internal class RecordedContent(
    val delegate: OutgoingContent,
    private val exchange: KtorExchange,
) : OutgoingContent.WriteChannelContent() {
    private companion object {
        const val CHUNK_SIZE = 8_192
    }

    override val contentType: ContentType?
        get() = delegate.contentType
    override val contentLength: Long?
        get() = delegate.contentLength
    override val status: HttpStatusCode?
        get() = delegate.status
    override val headers: Headers
        get() = delegate.headers

    override fun <T : Any> getProperty(key: AttributeKey<T>): T? = delegate.getProperty(key)

    override fun <T : Any> setProperty(
        key: AttributeKey<T>,
        value: T?,
    ) = delegate.setProperty(key, value)

    override suspend fun writeTo(channel: ByteWriteChannel) = coroutineScope {
        exchange.sending()
        val source = source(this)
        val buffer = ByteArray(CHUNK_SIZE)
        try {
            while (true) {
                val count = source.readAvailable(buffer)
                if (count == -1) break
                if (count == 0) continue
                exchange.sending(buffer.copyOf(count))
                channel.writeFully(buffer, 0, count)
                channel.flush()
            }
            source.closedCause?.let { throw it }
            exchange.sendingFinished()
        } finally {
            if (!source.isClosedForRead) source.cancel()
        }
    }

    private fun source(scope: CoroutineScope): ByteReadChannel = when (delegate) {
        is ReadChannelContent -> delegate.readFrom()
        is WriteChannelContent -> scope.writer { delegate.writeTo(this.channel) }.channel
        else -> ByteReadChannel.Empty
    }
}
