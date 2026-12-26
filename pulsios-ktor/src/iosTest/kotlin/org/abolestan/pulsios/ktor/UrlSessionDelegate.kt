package org.abolestan.pulsios.ktor

import platform.Foundation.NSURLAuthenticationChallenge
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLCredentialPersistence
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionAuthChallengeDisposition
import platform.Foundation.NSURLSessionAuthChallengePerformDefaultHandling
import platform.Foundation.NSURLSessionAuthChallengeUseCredential
import platform.Foundation.NSURLSessionTask
import platform.Foundation.NSURLSessionTaskDelegateProtocol
import platform.Foundation.create
import platform.darwin.NSObject

class UrlSessionDelegate : NSObject(), NSURLSessionTaskDelegateProtocol {
    var challenges = 0
        private set

    override fun URLSession(
        session: NSURLSession,
        task: NSURLSessionTask,
        didReceiveChallenge: NSURLAuthenticationChallenge,
        completionHandler: (NSURLSessionAuthChallengeDisposition, NSURLCredential?) -> Unit,
    ) {
        challenges++
        if (didReceiveChallenge.previousFailureCount > 0) {
            completionHandler(NSURLSessionAuthChallengePerformDefaultHandling, null)
        } else {
            completionHandler(
                NSURLSessionAuthChallengeUseCredential,
                NSURLCredential.create(
                    user = "user",
                    password = "pass",
                    persistence = NSURLCredentialPersistence.NSURLCredentialPersistenceNone,
                ),
            )
        }
    }
}
