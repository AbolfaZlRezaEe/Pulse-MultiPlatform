package org.abolestan.pulse.ktor

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.util.GZipEncoder
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.io.readByteArray
import org.abolestan.pulse.Pulse
import org.abolestan.pulse.capture.BoundedBody
import org.abolestan.pulse.capture.CaptureClaims
import org.abolestan.pulse.capture.TaskCompletion
import org.abolestan.pulse.model.ErrorRecord
import org.abolestan.pulse.model.MetricsRecord
import org.abolestan.pulse.model.RequestRecord
import org.abolestan.pulse.model.ResponseRecord
import org.abolestan.pulse.model.TaskType
import org.abolestan.pulse.model.TimingRecord
import org.abolestan.pulse.model.TransactionRecord
import org.abolestan.pulse.model.TransferSizeRecord
import org.abolestan.pulse.stream.EventStreamCapture
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Clock

@OptIn(ExperimentalAtomicApi::class)
internal class KtorExchange(
    request: HttpRequestBuilder,
    content: OutgoingContent?,
    taskType: TaskType,
    isShared: Boolean,
) {
    private companion object {
        const val ERROR_DOMAIN = "ktor"
        const val CANCELLED = "Cancelled"
        const val GZIP = "gzip"
        const val GZIP_FIRST: Byte = 0x1f
        const val GZIP_SECOND: Byte = 0x8b.toByte()
    }

    private val recorder = Pulse.recorder
    private val start = now()
    private val record = RequestRecord(
        url = request.url.buildString(),
        method = request.method.value,
        headers = headers(request, content),
    )
    private val id = recorder.start(record, taskType)
    private val claim = if (isShared) CaptureClaims.open(id, record.method, record.url) else null
    private val requestBody = BoundedBody(recorder.bodySizeLimit)
    private val responseBody = BoundedBody(recorder.bodySizeLimit)
    private val isFinished = AtomicBoolean(false)
    private var requestEnd: Long? = null
    private var responseStart: Long? = null
    private var response: ResponseRecord? = null
    private var protocol: String? = null
    private var events: EventStreamCapture? = null

    val isOwner: Boolean by lazy { claim == null || CaptureClaims.release(claim) }

    var isAdapted = false
        private set

    fun sent(bytes: ByteArray) {
        requestBody.reset()
        requestBody.append(bytes)
        requestEnd = now()
    }

    fun sending() = requestBody.reset()

    fun sending(bytes: ByteArray) = requestBody.append(bytes)

    fun sendingFinished() {
        requestEnd = now()
    }

    fun responded(
        status: HttpStatusCode,
        headers: Headers,
        version: HttpProtocolVersion,
    ) {
        responseStart = now()
        response = ResponseRecord(status.value, joined(headers))
        protocol = version.toString()
    }

    fun adapted(
        status: HttpStatusCode,
        headers: Headers,
        content: ByteReadChannel,
        job: Job,
    ): ByteReadChannel {
        isAdapted = true
        responseStart = now()
        response = ResponseRecord(status.value, joined(headers))
        val channel = body(content)
        job.invokeOnCompletion(channel::finish)
        return channel
    }

    fun body(content: ByteReadChannel): RecordedByteChannel {
        val head = response
        if (head != null && EventStreamCapture.isEventStream(head.contentType)) {
            events = EventStreamCapture(
                recorder = recorder,
                id = id,
                response = head,
            )
        }
        val total = head?.headers?.entries
            ?.firstOrNull { it.key.equals(HttpHeaders.ContentLength, ignoreCase = true) }
            ?.value?.toLongOrNull() ?: 0
        return RecordedByteChannel(
            delegate = content,
            onData = { bytes ->
                responseBody.append(bytes)
                events?.receive(bytes)
                if (total > 0) recorder.progress(id, responseBody.size, total)
            },
            onFinish = ::finish,
        )
    }

    fun socket(job: Job): KtorSocket = KtorSocket(
        recorder = recorder,
        id = id,
        url = record.url,
        response = response,
        job = job,
        onFinish = ::finish,
    )

    fun finish(cause: Throwable?) {
        val isFirst = isFinished.compareAndSet(
            expectedValue = false,
            newValue = true,
        )
        if (!isFirst) return
        events?.finish()
        val end = now()
        val sentBytes = requestBody.bytes()
        val sentSize = requestBody.size
        val receivedBytes = responseBody.bytes()
        val receivedSize = responseBody.size
        val error = cause?.takeUnless { events != null && it is CancellationException }?.let(::error)
        val head = response
        recorder.complete(id) {
            val decoded = decoded(receivedBytes, head)
            TaskCompletion(
                response = head,
                error = error,
                currentRequest = record,
                requestBody = sentBytes,
                requestBodySize = sentSize,
                responseBody = decoded,
                responseBodySize = decoded?.size?.toLong() ?: receivedSize,
                metrics = MetricsRecord(
                    taskStart = start,
                    taskEnd = end,
                    transactions = listOf(
                        TransactionRecord(
                            request = record,
                            response = head,
                            timing = TimingRecord(
                                fetchStart = start,
                                requestStart = start,
                                requestEnd = requestEnd,
                                responseStart = responseStart,
                                responseEnd = responseStart?.let { end },
                            ),
                            transferSize = TransferSizeRecord(
                                requestBodyBytesBeforeEncoding = sentSize,
                                requestBodyBytesSent = sentSize,
                                responseBodyBytesReceived = receivedSize,
                                responseBodyBytesAfterDecoding = decoded?.size?.toLong() ?: receivedSize,
                            ),
                            networkProtocol = protocol,
                        ),
                    ),
                ),
            )
        }
    }

    private fun decoded(
        bytes: ByteArray?,
        head: ResponseRecord?,
    ): ByteArray? {
        val isGzip = head?.headers.orEmpty().any {
            it.key.equals(HttpHeaders.ContentEncoding, ignoreCase = true) && it.value.equals(GZIP, ignoreCase = true)
        }
        if (bytes == null || !isGzip || bytes.size < 2 || bytes[0] != GZIP_FIRST || bytes[1] != GZIP_SECOND) {
            return bytes
        }
        return runCatching {
            runBlocking {
                GZipEncoder.decode(ByteReadChannel(bytes), EmptyCoroutineContext)
                    .readRemaining(recorder.bodySizeLimit + 1)
                    .readByteArray()
            }
        }.getOrDefault(bytes)
    }

    private fun error(cause: Throwable): ErrorRecord {
        val reason = if (cause is CancellationException) cause.cause ?: cause else cause
        return ErrorRecord(
            domain = ERROR_DOMAIN,
            code = -1,
            description = reason.toString(),
            shortDescription = if (reason is CancellationException) {
                CANCELLED
            } else {
                reason.message ?: reason::class.simpleName.orEmpty()
            },
        )
    }

    private fun headers(
        request: HttpRequestBuilder,
        content: OutgoingContent?,
    ): Map<String, String> {
        val headers = joined(request.headers.build()).toMutableMap()
        if (content != null) {
            headers.putAll(joined(content.headers))
            content.contentType?.let { headers[HttpHeaders.ContentType] = it.toString() }
            content.contentLength?.let { headers[HttpHeaders.ContentLength] = it.toString() }
        }
        return headers
    }

    private fun joined(headers: Headers): Map<String, String> =
        headers.entries().associate { it.key to it.value.joinToString(", ") }

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()
}
