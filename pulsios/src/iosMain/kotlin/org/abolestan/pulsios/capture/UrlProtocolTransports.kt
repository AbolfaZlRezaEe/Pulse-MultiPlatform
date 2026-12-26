package org.abolestan.pulsios.capture

import platform.Foundation.NSURLAuthenticationChallenge
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionAuthChallengeDisposition
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionTask
import kotlin.concurrent.Volatile

internal object UrlProtocolTransports {
    @Volatile
    private var latest: UrlProtocolTransport? = null

    val current: UrlProtocolTransport
        get() = latest ?: UrlProtocolTransport(NSURLSessionConfiguration.defaultSessionConfiguration(), null)
            .also { latest = it }

    fun use(
        configuration: NSURLSessionConfiguration,
        challengeHandler: (
            (
                NSURLSession,
                NSURLSessionTask,
                NSURLAuthenticationChallenge,
                (NSURLSessionAuthChallengeDisposition, NSURLCredential?) -> Unit,
            ) -> Unit
        )?,
    ) {
        val current = latest
        val handler = challengeHandler ?: current?.challengeHandler
        if (current?.configuration != configuration || current.challengeHandler != handler) {
            latest = UrlProtocolTransport(configuration, handler)
        }
    }
}
