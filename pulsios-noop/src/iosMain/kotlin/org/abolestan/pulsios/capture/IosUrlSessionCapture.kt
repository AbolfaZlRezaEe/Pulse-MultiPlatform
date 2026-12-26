package org.abolestan.pulsios.capture

import platform.Foundation.NSURLAuthenticationChallenge
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionAuthChallengeDisposition
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionTask

/** Does nothing: both `install` functions leave the configuration unchanged. */
object IosUrlSessionCapture {
    fun install(configuration: NSURLSessionConfiguration) = Unit

    fun install(
        configuration: NSURLSessionConfiguration,
        challengeHandler: (
            NSURLSession,
            NSURLSessionTask,
            NSURLAuthenticationChallenge,
            (NSURLSessionAuthChallengeDisposition, NSURLCredential?) -> Unit,
        ) -> Unit,
    ) = Unit
}
