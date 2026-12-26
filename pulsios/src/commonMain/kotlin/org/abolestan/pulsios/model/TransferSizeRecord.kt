package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** Bytes sent and received. */
@Serializable
data class TransferSizeRecord(
    val requestHeaderBytesSent: Long = 0,
    val requestBodyBytesBeforeEncoding: Long = 0,
    val requestBodyBytesSent: Long = 0,
    val responseHeaderBytesReceived: Long = 0,
    val responseBodyBytesReceived: Long = 0,
    val responseBodyBytesAfterDecoding: Long = 0,
) {
    val totalBytesSent: Long
        get() = requestHeaderBytesSent + requestBodyBytesSent

    val totalBytesReceived: Long
        get() = responseHeaderBytesReceived + responseBodyBytesReceived

    operator fun plus(other: TransferSizeRecord) = TransferSizeRecord(
        requestHeaderBytesSent = requestHeaderBytesSent + other.requestHeaderBytesSent,
        requestBodyBytesBeforeEncoding = requestBodyBytesBeforeEncoding + other.requestBodyBytesBeforeEncoding,
        requestBodyBytesSent = requestBodyBytesSent + other.requestBodyBytesSent,
        responseHeaderBytesReceived = responseHeaderBytesReceived + other.responseHeaderBytesReceived,
        responseBodyBytesReceived = responseBodyBytesReceived + other.responseBodyBytesReceived,
        responseBodyBytesAfterDecoding = responseBodyBytesAfterDecoding + other.responseBodyBytesAfterDecoding,
    )
}
