package org.abolestan.pulsios.capture

import platform.Foundation.NSData

class IosStreamCapture internal constructor() {
    fun open(
        statusCode: Int,
        headers: Map<String, String>,
    ) = Unit

    fun receive(data: NSData) = Unit

    fun message(
        text: String,
        isSent: Boolean,
    ) = Unit

    fun message(
        data: NSData,
        isSent: Boolean,
    ) = Unit

    fun ping() = Unit

    fun pong() = Unit

    fun close(
        code: Int,
        reason: NSData?,
        isSent: Boolean,
    ) = Unit

    fun finish() = Unit
}
