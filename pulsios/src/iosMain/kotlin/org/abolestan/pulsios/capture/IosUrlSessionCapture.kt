package org.abolestan.pulsios.capture

import org.abolestan.pulsios.Pulsios
import platform.Foundation.NSURLAuthenticationChallenge
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionAuthChallengeDisposition
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionTask

/**
 * Records `URLSession` traffic, including Ktor's Darwin engine, through an `NSURLProtocol`. Install it on the
 * configuration before you create the session.
 *
 * ```swift
 * let configuration = URLSessionConfiguration.default
 * IosUrlSessionCapture.shared.install(configuration: configuration)
 * let session = URLSession(configuration: configuration)
 * ```
 *
 * ```kotlin
 * HttpClient(Darwin) {
 *     engine { configureSession { IosUrlSessionCapture.install(this) } }
 * }
 * ```
 *
 * Limits:
 * - The protocol sends each request again on a session of its own, which copies the configuration installed last and
 *   uses the last challenge handler. Your session delegate gets no authentication challenges, so pinning and client
 *   certificates apply only through the handler given to `install`.
 * - WebSocket tasks, background sessions and `URLSession.shared` are not captured.
 * - Upload progress callbacks of your delegate are not called, and responses are not cached by your session.
 * - A redirect your delegate refuses is delivered with an empty body.
 * - A request body stream over 8 MB is sent chunked unless `Content-Length` is set, and cannot be sent again.
 *
 * In `pulsios-noop` it does nothing.
 */
object IosUrlSessionCapture {
    /**
     * Adds capture to [configuration] and starts Pulsios.
     *
     * @param configuration the configuration of a session you are about to create.
     */
    fun install(configuration: NSURLSessionConfiguration) = attach(configuration, null)

    /**
     * Adds capture to [configuration], starts Pulsios, and forwards authentication challenges to [challengeHandler].
     *
     * @param configuration the configuration of a session you are about to create.
     * @param challengeHandler answers challenges by calling its completion handler. It has the shape of Ktor's
     * `ChallengeHandler`, so a `CertificatePinner` can be passed.
     */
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
        Pulsios.start()
        UrlProtocolTransports.use(configuration, challengeHandler)
        val protocolClass = PulsiosUrlProtocol.`class`()
        val others = configuration.protocolClasses.orEmpty().filterNot { it == protocolClass }
        configuration.protocolClasses = listOf(protocolClass) + others
    }
}
