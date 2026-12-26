package org.abolestan.pulsios.capture

import okio.Buffer
import okio.ForwardingSink
import okio.ForwardingSource
import okio.Sink
import okio.Socket
import okio.Source
import java.io.IOException

internal class CapturingSocket(
    private val socket: Socket,
    private val onSent: (ByteArray) -> Unit,
    private val onReceived: (ByteArray) -> Unit,
    private val onFinish: (IOException?) -> Unit,
) : Socket {
    private var isFinished = false

    override val source: Source = object : ForwardingSource(socket.source) {
        override fun read(
            sink: Buffer,
            byteCount: Long,
        ): Long {
            val read = try {
                super.read(sink, byteCount)
            } catch (error: IOException) {
                finish(error)
                throw error
            }
            if (read == -1L) finish(null) else onReceived(copy(sink, sink.size - read, read))
            return read
        }

        override fun close() {
            try {
                super.close()
            } finally {
                finish(null)
            }
        }
    }

    override val sink: Sink = object : ForwardingSink(socket.sink) {
        override fun write(
            source: Buffer,
            byteCount: Long,
        ) {
            val bytes = copy(source, 0, byteCount)
            super.write(source, byteCount)
            onSent(bytes)
        }
    }

    override fun cancel() = socket.cancel()

    private fun copy(
        buffer: Buffer,
        offset: Long,
        byteCount: Long,
    ): ByteArray = Buffer()
        .also { buffer.copyTo(it, offset, byteCount) }
        .readByteArray()

    @Synchronized
    private fun finish(error: IOException?) {
        if (isFinished) return
        isFinished = true
        onFinish(error)
    }
}
