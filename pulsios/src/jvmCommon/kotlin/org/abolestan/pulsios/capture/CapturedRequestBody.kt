package org.abolestan.pulsios.capture

import okhttp3.MediaType
import okhttp3.RequestBody
import okio.Buffer
import okio.BufferedSink
import okio.ForwardingSink
import okio.buffer

internal class CapturedRequestBody(
    private val body: RequestBody,
    limit: Long,
) : RequestBody() {
    val capture = BodyCapture(limit)

    override fun contentType(): MediaType? = body.contentType()

    override fun contentLength(): Long = body.contentLength()

    override fun isOneShot(): Boolean = body.isOneShot()

    override fun writeTo(sink: BufferedSink) {
        capture.reset()
        val copying = object : ForwardingSink(sink) {
            override fun write(
                source: Buffer,
                byteCount: Long,
            ) {
                capture.append(source, 0, byteCount)
                super.write(source, byteCount)
            }
        }.buffer()
        body.writeTo(copying)
        copying.emit()
    }
}
