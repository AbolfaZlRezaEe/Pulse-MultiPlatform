package org.abolestan.pulsios.capture

import org.abolestan.pulsios.Pulsios
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.MetricsRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.model.TransactionRecord
import org.abolestan.pulsios.stream.EventStreamCapture
import platform.CoreFoundation.CFRunLoopWakeUp
import platform.Foundation.HTTPBody
import platform.Foundation.HTTPBodyStream
import platform.Foundation.HTTPMethod
import platform.Foundation.NSData
import platform.Foundation.NSDefaultRunLoopMode
import platform.Foundation.NSError
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSInputStream
import platform.Foundation.NSLock
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSRunLoop
import platform.Foundation.NSURLCacheStoragePolicy
import platform.Foundation.NSURLErrorCancelled
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLProtocol
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLResponse
import platform.Foundation.NSURLSessionDataTask
import platform.Foundation.NSURLSessionTaskMetrics
import platform.Foundation.allHTTPHeaderFields
import platform.Foundation.performInModes
import kotlin.concurrent.Volatile
import kotlin.time.Clock

internal class UrlProtocolLoad(
    private val owner: PulsiosUrlProtocol,
) {
    companion object {
        const val HANDLED = "org.abolestan.pulsios.handled"
        const val SCHEME_PREFIX = "http"
        private const val CANCELLED = "cancelled"
    }

    private val recorder = Pulsios.recorder
    private val transport = UrlProtocolTransports.current
    private val lock = NSLock()
    private val runLoop = NSRunLoop.currentRunLoop
    private val requestBody = BoundedBody(recorder.bodySizeLimit)
    private val responseBody = BoundedBody(recorder.bodySizeLimit)
    private val startedAt = now()

    @Volatile
    var isStopped = false
        private set

    @Volatile
    private var isRecorded = false
    private var task: NSURLSessionDataTask? = null
    private var id = ""
    private var request: RequestRecord = record(owner.request)
    private var response: ResponseRecord? = null
    private var events: EventStreamCapture? = null
    private var transactions = emptyList<TransactionRecord>()

    fun start() {
        id = CaptureClaims.take(request.method, request.url)
            ?: recorder.start(request, TaskType.DATA)
        val outgoing = owner.request.mutableCopy() as NSMutableURLRequest
        NSURLProtocol.setProperty(
            value = true,
            forKey = HANDLED,
            inRequest = outgoing,
        )
        val stream = outgoing.HTTPBodyStream
        if (outgoing.HTTPBody == null && stream != null) {
            UrlRequestBody(
                stream = stream,
                body = requestBody,
                load = this,
            ).attach(outgoing, ::send)
        } else {
            outgoing.HTTPBody?.let { requestBody.append(it.toByteArray()) }
            send(outgoing)
        }
    }

    fun stop() {
        isStopped = true
        val running = locked { task }
        finish(
            ErrorRecord(
                domain = NSURLErrorDomain.orEmpty(),
                code = NSURLErrorCancelled.toInt(),
                description = CANCELLED,
                shortDescription = CANCELLED,
            ),
        )
        running?.cancel()
    }

    fun received(response: NSURLResponse) {
        if (isRecorded) return
        val head = (response as? NSHTTPURLResponse)?.let(::record)
        this.response = head
        if (head != null && EventStreamCapture.isEventStream(head.contentType)) {
            events = EventStreamCapture(
                recorder = recorder,
                id = id,
                response = head,
            )
        }
        onClient {
            owner.client?.URLProtocol(
                protocol = owner,
                didReceiveResponse = response,
                cacheStoragePolicy = NSURLCacheStoragePolicy.NSURLCacheStorageNotAllowed,
            )
        }
    }

    fun received(data: NSData) {
        if (isRecorded) return
        val bytes = data.toByteArray()
        responseBody.append(bytes)
        events?.receive(bytes)
        onClient {
            owner.client?.URLProtocol(
                protocol = owner,
                didLoadData = data,
            )
        }
    }

    fun redirected(
        redirectResponse: NSHTTPURLResponse,
        newRequest: NSURLRequest,
    ) {
        val next = newRequest.mutableCopy() as NSMutableURLRequest
        NSURLProtocol.removePropertyForKey(HANDLED, inRequest = next)
        response = record(redirectResponse)
        finish(null)
        onClient {
            owner.client?.URLProtocol(
                protocol = owner,
                wasRedirectedToRequest = next,
                redirectResponse = redirectResponse,
            )
            owner.client?.URLProtocol(
                protocol = owner,
                didReceiveResponse = redirectResponse,
                cacheStoragePolicy = NSURLCacheStoragePolicy.NSURLCacheStorageNotAllowed,
            )
            owner.client?.URLProtocolDidFinishLoading(owner)
        }
        locked { task }?.cancel()
    }

    fun collected(metrics: NSURLSessionTaskMetrics) {
        transactions = UrlTransactionMetrics(metrics).records(request, response)
    }

    fun completed(error: NSError?) {
        if (isRecorded) return
        finish(
            error?.let {
                ErrorRecord(
                    domain = it.domain.orEmpty(),
                    code = it.code.toInt(),
                    description = it.localizedDescription,
                    shortDescription = it.localizedDescription,
                )
            },
        )
        onClient {
            if (error == null) {
                owner.client?.URLProtocolDidFinishLoading(owner)
            } else {
                owner.client?.URLProtocol(
                    protocol = owner,
                    didFailWithError = error,
                )
            }
        }
    }

    fun failed(error: NSError) {
        completed(error)
        locked { task }?.cancel()
    }

    private fun send(outgoing: NSMutableURLRequest) {
        locked {
            if (!isStopped) task = transport.task(outgoing, this).also { it.resume() }
        }
    }

    private fun finish(error: ErrorRecord?) {
        val isFirst = locked { !isRecorded.also { isRecorded = true } }
        if (!isFirst) return
        events?.finish()
        val end = now()
        val head = response
        val sent = requestBody.bytes()
        val sentSize = requestBody.size
        val received = responseBody.bytes()
        val receivedSize = responseBody.size
        val collected = transactions
        recorder.complete(id) {
            TaskCompletion(
                response = head,
                error = error,
                currentRequest = request,
                requestBody = sent,
                requestBodySize = sentSize,
                responseBody = received,
                responseBodySize = receivedSize,
                metrics = collected.takeIf { it.isNotEmpty() }?.let {
                    MetricsRecord(
                        taskStart = startedAt,
                        taskEnd = end,
                        transactions = it,
                    )
                },
            )
        }
    }

    private fun onClient(block: () -> Unit) {
        runLoop.performInModes(listOf(NSDefaultRunLoopMode)) {
            if (!isStopped) block()
        }
        CFRunLoopWakeUp(runLoop.getCFRunLoop())
    }

    private fun record(request: NSURLRequest): RequestRecord = RequestRecord(
        url = request.URL?.absoluteString.orEmpty(),
        method = request.HTTPMethod ?: "GET",
        headers = request.allHTTPHeaderFields.orEmpty().entries.associate { "${it.key}" to "${it.value}" },
    )

    private fun record(response: NSHTTPURLResponse): ResponseRecord = ResponseRecord(
        statusCode = response.statusCode.toInt(),
        headers = response.allHeaderFields.entries.associate { "${it.key}" to "${it.value}" },
    )

    private fun <T> locked(block: () -> T): T {
        lock.lock()
        return try {
            block()
        } finally {
            lock.unlock()
        }
    }

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()
}
