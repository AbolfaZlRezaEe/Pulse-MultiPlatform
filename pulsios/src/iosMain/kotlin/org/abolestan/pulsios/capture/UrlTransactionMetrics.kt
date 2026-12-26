package org.abolestan.pulsios.capture

import org.abolestan.pulsios.model.FetchType
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.TimingRecord
import org.abolestan.pulsios.model.TransactionRecord
import org.abolestan.pulsios.model.TransferSizeRecord
import platform.Foundation.NSDate
import platform.Foundation.NSURLSessionTaskMetrics
import platform.Foundation.NSURLSessionTaskMetricsResourceFetchType
import platform.Foundation.NSURLSessionTaskTransactionMetrics
import platform.Foundation.timeIntervalSince1970

internal class UrlTransactionMetrics(
    private val metrics: NSURLSessionTaskMetrics,
) {
    private companion object {
        const val MILLIS = 1_000
    }

    fun records(
        request: RequestRecord,
        response: ResponseRecord?,
    ): List<TransactionRecord> = metrics.transactionMetrics
        .filterIsInstance<NSURLSessionTaskTransactionMetrics>()
        .map { record(it, request, response) }

    private fun record(
        transaction: NSURLSessionTaskTransactionMetrics,
        request: RequestRecord,
        response: ResponseRecord?,
    ): TransactionRecord = TransactionRecord(
        request = request,
        response = response,
        fetchType = if (transaction.resourceFetchType == NSURLSessionTaskMetricsResourceFetchType.NSURLSessionTaskMetricsResourceFetchTypeLocalCache) {
            FetchType.LOCAL_CACHE
        } else {
            FetchType.NETWORK_LOAD
        },
        timing = TimingRecord(
            fetchStart = millis(transaction.fetchStartDate),
            domainLookupStart = millis(transaction.domainLookupStartDate),
            domainLookupEnd = millis(transaction.domainLookupEndDate),
            connectStart = millis(transaction.connectStartDate),
            secureConnectionStart = millis(transaction.secureConnectionStartDate),
            secureConnectionEnd = millis(transaction.secureConnectionEndDate),
            connectEnd = millis(transaction.connectEndDate),
            requestStart = millis(transaction.requestStartDate),
            requestEnd = millis(transaction.requestEndDate),
            responseStart = millis(transaction.responseStartDate),
            responseEnd = millis(transaction.responseEndDate),
        ),
        transferSize = TransferSizeRecord(
            requestHeaderBytesSent = transaction.countOfRequestHeaderBytesSent,
            requestBodyBytesBeforeEncoding = transaction.countOfRequestBodyBytesBeforeEncoding,
            requestBodyBytesSent = transaction.countOfRequestBodyBytesSent,
            responseHeaderBytesReceived = transaction.countOfResponseHeaderBytesReceived,
            responseBodyBytesReceived = transaction.countOfResponseBodyBytesReceived,
            responseBodyBytesAfterDecoding = transaction.countOfResponseBodyBytesAfterDecoding,
        ),
        networkProtocol = transaction.networkProtocolName,
        remoteAddress = transaction.remoteAddress,
        remotePort = transaction.remotePort?.intValue ?: 0,
        localAddress = transaction.localAddress,
        localPort = transaction.localPort?.intValue ?: 0,
        isProxyConnection = transaction.proxyConnection,
        isReusedConnection = transaction.reusedConnection,
    )

    private fun millis(date: NSDate?): Long? = date?.let { (it.timeIntervalSince1970 * MILLIS).toLong() }
}
