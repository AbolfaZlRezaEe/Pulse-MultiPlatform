package org.abolestan.pulsios.capture

import okio.Buffer
import okio.ForwardingSource
import okio.Source
import java.io.IOException

internal class CapturingSource(
    source: Source,
    private val capture: BodyCapture,
    private val onProgress: ((Long) -> Unit)?,
    private val onData: ((ByteArray) -> Unit)?,
    private val onFinish: (IOException?) -> Unit,
) : ForwardingSource(source) {
    private companion object {
        const val PROGRESS_INTERVAL_NANOS = 250_000_000L
    }

    private var isFinished = false
    private var progressedAt = System.nanoTime()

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
        if (read == -1L) {
            finish(null)
            return read
        }
        capture.append(sink, sink.size - read, read)
        onData?.let { listener ->
            val copy = Buffer()
            sink.copyTo(copy, sink.size - read, read)
            listener(copy.readByteArray())
        }
        reportProgress()
        return read
    }

    override fun close() {
        try {
            super.close()
        } finally {
            finish(null)
        }
    }

    private fun reportProgress() {
        val listener = onProgress ?: return
        val now = System.nanoTime()
        if (now - progressedAt < PROGRESS_INTERVAL_NANOS) return
        progressedAt = now
        listener(capture.size)
    }

    private fun finish(error: IOException?) {
        if (isFinished) return
        isFinished = true
        onFinish(error)
    }
}
