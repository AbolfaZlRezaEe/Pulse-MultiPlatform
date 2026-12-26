package org.abolestan.pulsios.capture

import org.abolestan.pulsios.Pulsios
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
import org.abolestan.pulsios.stream.WebSocketCapture
import platform.Foundation.NSData

/**
 * Reports traffic by hand, for clients that are not captured automatically. Do not report a request that
 * `IosUrlSessionCapture` or the Ktor plugin already records.
 *
 * ```swift
 * let id = IosNetworkCapture.shared.start(
 *     url: "https://example.com/users",
 *     method: "GET",
 *     headers: [:],
 *     taskType: "DATA"
 * )
 * // finish with IosNetworkCapture.shared.complete(id: id, ...)
 * ```
 *
 * In `pulsios-noop` it does nothing.
 */
object IosNetworkCapture {
    /**
     * Records the start of a request and starts Pulsios.
     *
     * @param url the full URL.
     * @param method the HTTP method.
     * @param headers the request headers.
     * @param taskType `DATA`, `DOWNLOAD`, `UPLOAD`, `STREAM` or `WEB_SOCKET`. Anything else counts as `DATA`.
     * @return the id of the request, or an empty string in `pulsios-noop`.
     */
    fun start(
        url: String,
        method: String,
        headers: Map<String, String>,
        taskType: String,
    ): String {
        Pulsios.start()
        return Pulsios.recorder.start(
            request = RequestRecord(url = url, method = method, headers = headers),
            taskType = TaskType.entries.firstOrNull { it.name == taskType } ?: TaskType.DATA,
        )
    }

    /**
     * Starts recording a server sent events response. Give the data to [IosStreamCapture.receive], then call
     * [IosStreamCapture.finish] and [complete].
     *
     * @param id the id from [start].
     * @param statusCode the response status.
     * @param headers the response headers.
     * @return `null` if the content type is not `text/event-stream`, and always in `pulsios-noop`.
     */
    fun eventStream(
        id: String,
        statusCode: Int,
        headers: Map<String, String>,
    ): IosStreamCapture? {
        val response = ResponseRecord(statusCode, headers)
        if (!EventStreamCapture.isEventStream(response.contentType)) return null
        val recorder = Pulsios.recorder
        return IosStreamCapture(
            events = EventStreamCapture(
                recorder = recorder,
                id = id,
                response = response,
            ),
            socket = null,
            payloadLimit = recorder.streamPayloadLimit,
        )
    }

    /**
     * Starts recording a WebSocket. Call [IosStreamCapture.open] first: frames reported before it are ignored.
     * Call [complete] when the connection ends.
     *
     * @param id the id from [start].
     * @param url the WebSocket URL. A Socket.IO URL is decoded as Socket.IO.
     */
    fun webSocket(
        id: String,
        url: String,
    ): IosStreamCapture {
        val recorder = Pulsios.recorder
        return IosStreamCapture(
            events = null,
            socket = WebSocketCapture(
                recorder = recorder,
                id = id,
                url = url,
            ),
            payloadLimit = recorder.streamPayloadLimit,
        )
    }

    /**
     * Updates the progress of a request.
     *
     * @param id the id from [start].
     * @param completed bytes done.
     * @param total bytes expected.
     */
    fun progress(
        id: String,
        completed: Long,
        total: Long,
    ) = Pulsios.recorder.progress(id, completed, total)

    /**
     * Records the result of a request. It fails if [errorDomain] is set or [statusCode] is 400 or higher.
     * Times are in milliseconds since 1970.
     *
     * @param id the id from [start].
     * @param statusCode the response status, or 0 if there was no response.
     * @param responseHeaders the response headers.
     * @param currentUrl the URL last requested, after redirects.
     * @param currentMethod the method last used.
     * @param currentHeaders the headers last sent.
     * @param requestBody the request body, if you have it. Bodies over 8 MB are not stored.
     * @param requestBodySize the request body size in bytes.
     * @param responseBody the response body, if you have it.
     * @param responseBodySize the response body size in bytes.
     * @param errorDomain the error domain, or `null` on success.
     * @param errorCode the error code.
     * @param errorDescription the error text.
     * @param taskStart when the request started. Used only if [transactions] is not empty.
     * @param taskEnd when it ended. Used only if [transactions] is not empty.
     * @param redirectCount number of redirects.
     * @param transactions one map for each round trip, or an empty list. Keys: `url`, `method`, `requestHeaders`,
     * `statusCode`, `responseHeaders`, `fetchType` (a `FetchType` name), the time fields of `TimingRecord`, the size fields
     * of `TransferSizeRecord`, `networkProtocol`, `remoteAddress`, `remotePort`, `localAddress`, `localPort`,
     * `tlsCipherSuite`, `tlsVersion`, `isCellular`, `isExpensive`, `isConstrained`, `isProxyConnection`,
     * `isReusedConnection`, `isMultipath`.
     */
    fun complete(
        id: String,
        statusCode: Int,
        responseHeaders: Map<String, String>,
        currentUrl: String,
        currentMethod: String,
        currentHeaders: Map<String, String>,
        requestBody: NSData?,
        requestBodySize: Long,
        responseBody: NSData?,
        responseBodySize: Long,
        errorDomain: String?,
        errorCode: Int,
        errorDescription: String?,
        taskStart: Long,
        taskEnd: Long,
        redirectCount: Int,
        transactions: List<Map<String, Any?>>,
    ) {
        Pulsios.recorder.complete(id) {
            val records = transactions.map(::transaction)
            TaskCompletion(
                response = if (statusCode > 0 || responseHeaders.isNotEmpty()) {
                    ResponseRecord(statusCode, responseHeaders)
                } else {
                    null
                },
                error = errorDomain?.let {
                    ErrorRecord(
                        domain = it,
                        code = errorCode,
                        description = errorDescription.orEmpty(),
                        shortDescription = errorDescription.orEmpty(),
                    )
                },
                currentRequest = RequestRecord(url = currentUrl, method = currentMethod, headers = currentHeaders),
                requestBody = requestBody?.toByteArray(),
                requestBodySize = requestBodySize,
                responseBody = responseBody?.toByteArray(),
                responseBodySize = responseBodySize,
                metrics = if (records.isEmpty()) {
                    null
                } else {
                    MetricsRecord(
                        taskStart = taskStart,
                        taskEnd = taskEnd,
                        redirectCount = redirectCount,
                        transactions = records,
                    )
                },
                isFromCache = records.lastOrNull()?.fetchType == FetchType.LOCAL_CACHE,
            )
        }
    }

    private fun transaction(values: Map<String, Any?>): TransactionRecord {
        fun number(key: String): Long? = (values[key] as? Number)?.toLong()
        fun text(key: String): String? = values[key] as? String
        fun flag(key: String): Boolean = values[key] as? Boolean == true

        @Suppress("UNCHECKED_CAST")
        fun map(key: String): Map<String, String> = values[key] as? Map<String, String> ?: emptyMap()

        val status = number("statusCode")?.toInt()
        return TransactionRecord(
            request = RequestRecord(
                url = text("url").orEmpty(),
                method = text("method").orEmpty(),
                headers = map("requestHeaders"),
            ),
            response = status?.let { ResponseRecord(it, map("responseHeaders")) },
            fetchType = FetchType.entries.firstOrNull { it.name == text("fetchType") } ?: FetchType.UNKNOWN,
            timing = TimingRecord(
                fetchStart = number("fetchStart"),
                domainLookupStart = number("domainLookupStart"),
                domainLookupEnd = number("domainLookupEnd"),
                connectStart = number("connectStart"),
                secureConnectionStart = number("secureConnectionStart"),
                secureConnectionEnd = number("secureConnectionEnd"),
                connectEnd = number("connectEnd"),
                requestStart = number("requestStart"),
                requestEnd = number("requestEnd"),
                responseStart = number("responseStart"),
                responseEnd = number("responseEnd"),
            ),
            transferSize = TransferSizeRecord(
                requestHeaderBytesSent = number("requestHeaderBytesSent") ?: 0,
                requestBodyBytesBeforeEncoding = number("requestBodyBytesBeforeEncoding") ?: 0,
                requestBodyBytesSent = number("requestBodyBytesSent") ?: 0,
                responseHeaderBytesReceived = number("responseHeaderBytesReceived") ?: 0,
                responseBodyBytesReceived = number("responseBodyBytesReceived") ?: 0,
                responseBodyBytesAfterDecoding = number("responseBodyBytesAfterDecoding") ?: 0,
            ),
            networkProtocol = text("networkProtocol"),
            remoteAddress = text("remoteAddress"),
            remotePort = number("remotePort")?.toInt() ?: 0,
            localAddress = text("localAddress"),
            localPort = number("localPort")?.toInt() ?: 0,
            tlsCipherSuite = text("tlsCipherSuite"),
            tlsVersion = text("tlsVersion"),
            isCellular = flag("isCellular"),
            isExpensive = flag("isExpensive"),
            isConstrained = flag("isConstrained"),
            isProxyConnection = flag("isProxyConnection"),
            isReusedConnection = flag("isReusedConnection"),
            isMultipath = flag("isMultipath"),
        )
    }
}
