package org.abolestan.pulsios.capture

import okhttp3.Call
import okhttp3.Connection
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.buffer
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.FetchType
import org.abolestan.pulsios.model.MetricsRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.model.TimingRecord
import org.abolestan.pulsios.model.TransactionRecord
import org.abolestan.pulsios.model.TransferSizeRecord
import org.abolestan.pulsios.stream.EventStreamCapture
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.Collections
import java.util.WeakHashMap

/** The implementation behind `pulsiosInterceptor()`. Use `addPulsios()` in apps. */
internal class OkHttpRecorder(
    private val recorder: () -> NetworkRecorder?,
) : Interceptor, EventListener.Factory {
    private companion object {
        const val ERROR_DOMAIN = "java.io"
        const val MULTIPART = "multipart"
        const val CONTENT_TYPE = "Content-Type"
        const val CONTENT_ENCODING = "Content-Encoding"
        const val HTTP_SWITCHING_PROTOCOLS = 101
        const val UPGRADE = "Upgrade"
        const val WEB_SOCKET = "websocket"
        const val HTTP_SCHEME = "http"
        const val WEB_SOCKET_SCHEME = "ws"
        const val UNEXPECTED_END = "The connection ended without a close frame"
    }

    private val calls: MutableMap<Call, OkHttpCall> = Collections.synchronizedMap(WeakHashMap())

    override fun create(call: Call): EventListener {
        val state = OkHttpCall()
        calls[call] = state
        return listener(state)
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val recorder = recorder() ?: return chain.proceed(request)
        val state = calls[chain.call()] ?: OkHttpCall()
        val isUpload = request.body?.contentType()?.type == MULTIPART
        val taskType = when {
            isWebSocket(request) -> TaskType.WEB_SOCKET
            isUpload -> TaskType.UPLOAD
            else -> TaskType.DATA
        }
        val id = CaptureClaims.take(request.method, request.url.toString())
            ?: recorder.start(record(request), taskType)
        val requestBody = request.body
            ?.takeUnless { it.isDuplex() }
            ?.let { CapturedRequestBody(it, recorder.bodySizeLimit) }
        val capturedRequest = if (requestBody == null) {
            request
        } else {
            request.newBuilder()
                .method(request.method, requestBody)
                .build()
        }
        val response = try {
            chain.proceed(capturedRequest)
        } catch (error: IOException) {
            complete(
                state = state,
                id = id,
                response = null,
                requestBody = requestBody?.capture,
                responseBody = null,
                error = error,
            )
            throw error
        }
        captured(
            request = request,
            response = response,
            id = id,
        )?.let { return it }
        val body = response.body
        val capture = BodyCapture(recorder.bodySizeLimit)
        if (response.code == HTTP_SWITCHING_PROTOCOLS || body.contentLength() == 0L) {
            complete(
                state = state,
                id = id,
                response = response,
                requestBody = requestBody?.capture,
                responseBody = capture,
                error = null,
            )
            return response
        }
        val events = if (EventStreamCapture.isEventStream(response.header(CONTENT_TYPE))) {
            EventStreamCapture(
                recorder = recorder,
                id = id,
                response = ResponseRecord(response.code, headers(response.headers)),
            )
        } else {
            null
        }
        val source = CapturingSource(
            source = body.source(),
            capture = capture,
            onProgress = if (body.contentLength() > 0) {
                { recorder.progress(id, it, body.contentLength()) }
            } else {
                null
            },
            onData = events?.let { it::receive },
            onFinish = { error ->
                events?.finish()
                complete(
                    state = state,
                    id = id,
                    response = response,
                    requestBody = requestBody?.capture,
                    responseBody = capture,
                    error = error,
                )
            },
        )
        return response.newBuilder()
            .body(source.buffer().asResponseBody(body.contentType(), body.contentLength()))
            .build()
    }

    private fun headers(headers: Headers): Map<String, String> =
        headers.names().associateWith { headers.values(it).joinToString(", ") }

    private fun record(request: Request): RequestRecord {
        val headers = headers(request.headers).toMutableMap()
        request.body?.contentType()?.let { headers.getOrPut(CONTENT_TYPE) { it.toString() } }
        return RequestRecord(
            url = request.url.toString().let {
                if (isWebSocket(request)) WEB_SOCKET_SCHEME + it.removePrefix(HTTP_SCHEME) else it
            },
            method = request.method,
            headers = headers,
        )
    }

    private fun record(error: IOException): ErrorRecord = ErrorRecord(
        domain = ERROR_DOMAIN,
        code = -1,
        description = error.toString(),
        shortDescription = error.message ?: error.javaClass.simpleName,
    )

    private fun isWebSocket(request: Request): Boolean =
        request.header(UPGRADE).equals(WEB_SOCKET, ignoreCase = true)

    private fun captured(
        request: Request,
        response: Response,
        id: String,
    ): Response? {
        val socket = response.socket
        if (socket == null || !isWebSocket(request)) return null
        val recorder = recorder() ?: return null
        val traffic = WebSocketTraffic(
            recorder = recorder,
            id = id,
            url = request.url.toString(),
            response = ResponseRecord(response.code, headers(response.headers)),
        )
        val capturing = CapturingSocket(
            socket = socket,
            onSent = traffic::sent,
            onReceived = traffic::received,
            onFinish = { error ->
                recorder.complete(id) {
                    TaskCompletion(
                        error = if (traffic.isClosed) null else record(error ?: IOException(UNEXPECTED_END)),
                        currentRequest = record(response.networkResponse?.request ?: response.request),
                    )
                }
            },
        )
        return response.newBuilder()
            .socket(capturing)
            .build()
    }

    private fun complete(
        state: OkHttpCall,
        id: String,
        response: Response?,
        requestBody: BodyCapture?,
        responseBody: BodyCapture?,
        error: IOException?,
    ) {
        val now = System.currentTimeMillis()
        if (state.current.request.url.isNotEmpty()) {
            state.transactions += state.current
            state.current = TransactionRecord(request = RequestRecord(url = "", method = ""))
        }
        val transactions = state.transactions.toList()
        recorder()?.complete(id) {
            completion(
                state = state,
                recorded = transactions,
                response = response,
                requestBody = requestBody,
                responseBody = responseBody,
                error = error,
                finishedAt = now,
            )
        }
    }

    private fun completion(
        state: OkHttpCall,
        recorded: List<TransactionRecord>,
        response: Response?,
        requestBody: BodyCapture?,
        responseBody: BodyCapture?,
        error: IOException?,
        finishedAt: Long,
    ): TaskCompletion {
        val isFromCache = response != null && response.networkResponse == null && response.cacheResponse != null
        val requestSize = requestBody?.size ?: 0
        val responseSize = responseBody?.size ?: 0
        val transactions = recorded.mapIndexed { index, transaction ->
            val isLast = index == recorded.lastIndex
            val timing = transaction.timing
            transaction.copy(
                fetchType = if (isFromCache) FetchType.LOCAL_CACHE else FetchType.NETWORK_LOAD,
                timing = if (isLast && timing.responseStart != null && timing.responseEnd == null) {
                    timing.copy(responseEnd = finishedAt)
                } else {
                    timing
                },
                transferSize = if (isLast) {
                    transaction.transferSize.copy(
                        requestBodyBytesBeforeEncoding = requestSize,
                        responseBodyBytesReceived = receivedBytes(
                            transferSize = transaction.transferSize,
                            response = response,
                            responseSize = responseSize,
                            isFromCache = isFromCache,
                        ),
                        responseBodyBytesAfterDecoding = responseSize,
                    )
                } else {
                    transaction.transferSize
                },
            )
        }
        return TaskCompletion(
            response = response?.let { ResponseRecord(it.code, headers(it.headers)) },
            error = error?.let(::record),
            currentRequest = response?.let { record(it.networkResponse?.request ?: it.request) },
            requestBody = requestBody?.bytes(),
            requestBodySize = requestSize,
            responseBody = responseBody?.bytes(),
            responseBodySize = responseSize,
            metrics = MetricsRecord(
                taskStart = state.taskStart,
                taskEnd = finishedAt,
                redirectCount = transactions.count { it.response?.statusCode in 300..399 },
                transactions = transactions,
            ),
            isFromCache = isFromCache,
        )
    }

    private fun receivedBytes(
        transferSize: TransferSizeRecord,
        response: Response?,
        responseSize: Long,
        isFromCache: Boolean,
    ): Long {
        val isEncoded = response?.networkResponse?.header(CONTENT_ENCODING) != null
        return if (transferSize.responseBodyBytesReceived > 0 || isEncoded || isFromCache) {
            transferSize.responseBodyBytesReceived
        } else {
            responseSize
        }
    }

    private fun listener(state: OkHttpCall): EventListener = object : EventListener() {
        private var connectionTiming = TimingRecord()
        private var localAddress: InetSocketAddress? = null
        private var remoteAddress: InetSocketAddress? = null
        private var isNewConnection = false

        private fun now() = System.currentTimeMillis()

        private fun timing(change: (TimingRecord) -> TimingRecord) {
            state.current = state.current.copy(timing = change(state.current.timing))
        }

        override fun callStart(call: Call) {
            state.taskStart = now()
        }

        override fun dnsStart(
            call: Call,
            domainName: String,
        ) {
            connectionTiming = connectionTiming.copy(domainLookupStart = now())
        }

        override fun dnsEnd(
            call: Call,
            domainName: String,
            inetAddressList: List<InetAddress>,
        ) {
            connectionTiming = connectionTiming.copy(domainLookupEnd = now())
        }

        override fun connectStart(
            call: Call,
            inetSocketAddress: InetSocketAddress,
            proxy: Proxy,
        ) {
            isNewConnection = true
            connectionTiming = connectionTiming.copy(connectStart = now())
        }

        override fun secureConnectStart(call: Call) {
            connectionTiming = connectionTiming.copy(secureConnectionStart = now())
        }

        override fun secureConnectEnd(
            call: Call,
            handshake: Handshake?,
        ) {
            connectionTiming = connectionTiming.copy(secureConnectionEnd = now())
        }

        override fun connectEnd(
            call: Call,
            inetSocketAddress: InetSocketAddress,
            proxy: Proxy,
            protocol: Protocol?,
        ) {
            connectionTiming = connectionTiming.copy(connectEnd = now())
        }

        override fun connectionAcquired(
            call: Call,
            connection: Connection,
        ) {
            val socket = connection.socket()
            localAddress = InetSocketAddress(socket.localAddress, socket.localPort)
            remoteAddress = InetSocketAddress(socket.inetAddress, socket.port)
            val handshake = connection.handshake()
            state.current = state.current.copy(
                networkProtocol = connection.protocol().toString(),
                remoteAddress = remoteAddress?.address?.hostAddress,
                remotePort = socket.port,
                localAddress = localAddress?.address?.hostAddress,
                localPort = socket.localPort,
                tlsCipherSuite = handshake?.cipherSuite?.javaName,
                tlsVersion = handshake?.tlsVersion?.javaName,
                isProxyConnection = connection.route().proxy.type() != Proxy.Type.DIRECT,
                isReusedConnection = !isNewConnection,
                timing = connectionTiming.copy(fetchStart = connectionTiming.domainLookupStart ?: now()),
            )
            connectionTiming = TimingRecord()
            isNewConnection = false
        }

        override fun requestHeadersStart(call: Call) {
            timing { it.copy(requestStart = now()) }
        }

        override fun requestHeadersEnd(
            call: Call,
            request: Request,
        ) {
            state.current = state.current.copy(
                request = record(request),
                transferSize = state.current.transferSize.copy(requestHeaderBytesSent = request.headers.byteCount()),
            )
            timing { it.copy(requestEnd = now()) }
        }

        override fun requestBodyEnd(
            call: Call,
            byteCount: Long,
        ) {
            state.current = state.current.copy(
                transferSize = state.current.transferSize.copy(requestBodyBytesSent = byteCount),
            )
            timing { it.copy(requestEnd = now()) }
        }

        override fun responseHeadersStart(call: Call) {
            timing { it.copy(responseStart = now()) }
        }

        override fun responseHeadersEnd(
            call: Call,
            response: Response,
        ) {
            state.current = state.current.copy(
                response = ResponseRecord(response.code, headers(response.headers)),
                transferSize = state.current.transferSize.copy(
                    responseHeaderBytesReceived = response.headers.byteCount(),
                ),
            )
            if (response.code in 300..399) {
                timing { it.copy(responseEnd = now()) }
                state.transactions += state.current
                state.current = TransactionRecord(request = RequestRecord(url = "", method = ""))
            }
        }

        override fun responseBodyEnd(
            call: Call,
            byteCount: Long,
        ) {
            val received = state.current.transferSize.copy(responseBodyBytesReceived = byteCount)
            if (state.current.request.url.isNotEmpty()) {
                state.current = state.current.copy(transferSize = received)
                timing { it.copy(responseEnd = now()) }
            }
        }
    }
}
