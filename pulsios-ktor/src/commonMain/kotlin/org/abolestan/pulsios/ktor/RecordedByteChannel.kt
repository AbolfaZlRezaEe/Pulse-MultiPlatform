package org.abolestan.pulsios.ktor

import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlin.concurrent.Volatile
import kotlinx.io.Buffer
import kotlinx.io.Source
import kotlinx.io.readByteArray

@OptIn(InternalAPI::class)
internal class RecordedByteChannel(
    private val delegate: ByteReadChannel,
    private val onData: (ByteArray) -> Unit,
    private val onFinish: (Throwable?) -> Unit,
) : ByteReadChannel {
    private val buffer = Buffer()

    @Volatile
    private var isRead = false

    override val closedCause: Throwable?
        get() = delegate.closedCause

    override val isClosedForRead: Boolean
        get() = buffer.exhausted() && delegate.isClosedForRead

    @InternalAPI
    override val readBuffer: Source
        get() = buffer

    override suspend fun awaitContent(min: Int): Boolean {
        isRead = true
        try {
            while (buffer.size < min) {
                val hasMore = delegate.awaitContent(1)
                drain()
                if (!hasMore) break
            }
        } catch (cause: Throwable) {
            finish(cause)
            throw cause
        }
        if (delegate.isClosedForRead) finish(delegate.closedCause)
        return buffer.size >= min
    }

    override fun cancel(cause: Throwable?) {
        onFinish(null)
        delegate.cancel(cause)
    }

    fun abandoned(cause: Throwable?) = onFinish(cause.takeIf { isRead })

    private fun finish(cause: Throwable?) = onFinish(cause)

    private fun drain() {
        val source = delegate.readBuffer
        if (source.exhausted()) return
        val bytes = source.readByteArray()
        onData(bytes)
        buffer.write(bytes)
    }
}
