package org.abolestan.pulse.capture

import platform.Foundation.NSURLAuthenticationChallenge
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionAuthChallengeDisposition
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionTask

object IosUrlSessionCapture {
    fun install(configuration: NSURLSessionConfiguration) = attach(configuration, null)

    fun install(
        configuration: NSURLSessionConfiguration,
        challengeHandler: (
            NSURLSession,
            NSURLSessionTask,
            NSURLAuthenticationChallenge,
            (NSURLSessionAuthChallengeDisposition, NSURLCredential?) -> Unit,
        ) -> Unit,
    ) = attach(configuration, challengeHandler)

    private fun attach(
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
        UrlProtocolTransports.use(configuration, challengeHandler)
        val protocolClass = PulseUrlProtocol.`class`()
        val others = configuration.protocolClasses.orEmpty().filterNot { it == protocolClass }
        configuration.protocolClasses = listOf(protocolClass) + others
    }
}
