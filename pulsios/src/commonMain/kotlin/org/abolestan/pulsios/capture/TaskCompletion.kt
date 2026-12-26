package org.abolestan.pulsios.capture

import org.abolestan.pulsios.InternalPulsiosApi
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.MetricsRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord

/** The result of a request, passed to `NetworkRecorder.complete`. */
@InternalPulsiosApi
class TaskCompletion(
    val response: ResponseRecord? = null,
    val error: ErrorRecord? = null,
    val currentRequest: RequestRecord? = null,
    val requestBody: ByteArray? = null,
    val requestBodySize: Long = requestBody?.size?.toLong() ?: 0,
    val responseBody: ByteArray? = null,
    val responseBodySize: Long = responseBody?.size?.toLong() ?: 0,
    val metrics: MetricsRecord? = null,
    val isFromCache: Boolean = false,
)
