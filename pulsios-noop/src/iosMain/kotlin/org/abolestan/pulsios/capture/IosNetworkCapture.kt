package org.abolestan.pulsios.capture

import platform.Foundation.NSData

/** Does nothing: nothing is recorded. */
object IosNetworkCapture {
    /** Returns an empty id. */
    fun start(
        url: String,
        method: String,
        headers: Map<String, String>,
        taskType: String,
    ): String = ""

    /** Returns `null`. */
    fun eventStream(
        id: String,
        statusCode: Int,
        headers: Map<String, String>,
    ): IosStreamCapture? = null

    /** Returns a capture that does nothing. */
    fun webSocket(
        id: String,
        url: String,
    ): IosStreamCapture = IosStreamCapture()

    fun progress(
        id: String,
        completed: Long,
        total: Long,
    ) = Unit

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
    ) = Unit
}
