package org.abolestan.pulse.capture

import org.abolestan.pulse.model.ErrorRecord
import org.abolestan.pulse.model.MetricsRecord
import org.abolestan.pulse.model.RequestRecord
import org.abolestan.pulse.model.ResponseRecord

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
