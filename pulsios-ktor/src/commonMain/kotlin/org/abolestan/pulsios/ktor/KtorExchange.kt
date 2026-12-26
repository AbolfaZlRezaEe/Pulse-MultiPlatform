package org.abolestan.pulsios.ktor

import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import org.abolestan.pulsios.Pulsios
import org.abolestan.pulsios.capture.BoundedBody
import org.abolestan.pulsios.capture.CaptureClaims
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.MetricsRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.model.TimingRecord
import org.abolestan.pulsios.model.TransactionRecord
import org.abolestan.pulsios.model.TransferSizeRecord
import org.abolestan.pulsios.stream.EventStreamCapture
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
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
        const val PROGRESS_INTERVAL = 250L
    }

    private val recorder = Pulsios.recorder
    private val start = now()
    private var progressedAt = start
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
        job.invokeOnCompletion(channel::abandoned)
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
                progress(total)
            },
            onFinish = ::finish,
        )
    }

    private fun progress(total: Long) {
        if (total <= 0) return
        val current = now()
        if (current - progressedAt < PROGRESS_INTERVAL) return
        progressedAt = current
        recorder.progress(id, responseBody.size, total)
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
            TaskCompletion(
                response = head,
                error = error,
                currentRequest = record,
                requestBody = sentBytes,
                requestBodySize = sentSize,
                responseBody = receivedBytes,
                responseBodySize = receivedSize,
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
                                responseBodyBytesAfterDecoding = receivedSize,
                            ),
                            networkProtocol = protocol,
                        ),
                    ),
                ),
            )
        }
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
