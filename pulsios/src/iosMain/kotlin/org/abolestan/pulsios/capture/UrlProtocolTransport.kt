package org.abolestan.pulsios.capture

import platform.Foundation.NSError
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSData
import platform.Foundation.NSLock
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURLAuthenticationChallenge
import platform.Foundation.NSURLCredential
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLResponse
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionAuthChallengeDisposition
import platform.Foundation.NSURLSessionAuthChallengePerformDefaultHandling
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDataDelegateProtocol
import platform.Foundation.NSURLSessionDataTask
import platform.Foundation.NSURLSessionResponseAllow
import platform.Foundation.NSURLSessionResponseDisposition
import platform.Foundation.NSURLSessionTask
import platform.Foundation.NSURLSessionTaskMetrics
import platform.darwin.NSObject

internal class UrlProtocolTransport(
    val configuration: NSURLSessionConfiguration,
    val challengeHandler: (
        (
            NSURLSession,
            NSURLSessionTask,
            NSURLAuthenticationChallenge,
            (NSURLSessionAuthChallengeDisposition, NSURLCredential?) -> Unit,
        ) -> Unit
    )?,
) : NSObject(), NSURLSessionDataDelegateProtocol {
    private val lock = NSLock()
    private val loads = mutableMapOf<NSURLSessionTask, UrlProtocolLoad>()
    private val session: NSURLSession by lazy {
        val copied = configuration.copy() as NSURLSessionConfiguration
        val protocolClass = PulsiosUrlProtocol.`class`()
        copied.protocolClasses = copied.protocolClasses.orEmpty().filterNot { it == protocolClass }
        val queue = NSOperationQueue().apply { maxConcurrentOperationCount = 1 }
        NSURLSession.sessionWithConfiguration(
            configuration = copied,
            delegate = this,
            delegateQueue = queue,
        )
    }

    fun task(
        request: NSURLRequest,
        load: UrlProtocolLoad,
    ): NSURLSessionDataTask = locked {
        session.dataTaskWithRequest(request).also { loads[it] = load }
    }

    override fun URLSession(
        session: NSURLSession,
        dataTask: NSURLSessionDataTask,
        didReceiveResponse: NSURLResponse,
        completionHandler: (NSURLSessionResponseDisposition) -> Unit,
    ) {
        load(dataTask)?.received(didReceiveResponse)
        completionHandler(NSURLSessionResponseAllow)
    }

    override fun URLSession(
        session: NSURLSession,
        dataTask: NSURLSessionDataTask,
        didReceiveData: NSData,
    ) {
        load(dataTask)?.received(didReceiveData)
    }

    override fun URLSession(
        session: NSURLSession,
        task: NSURLSessionTask,
        willPerformHTTPRedirection: NSHTTPURLResponse,
        newRequest: NSURLRequest,
        completionHandler: (NSURLRequest?) -> Unit,
    ) {
        load(task)?.redirected(willPerformHTTPRedirection, newRequest)
        completionHandler(null)
    }

    override fun URLSession(
        session: NSURLSession,
        task: NSURLSessionTask,
        didReceiveChallenge: NSURLAuthenticationChallenge,
        completionHandler: (NSURLSessionAuthChallengeDisposition, NSURLCredential?) -> Unit,
    ) {
        val handler = challengeHandler
            ?: return completionHandler(NSURLSessionAuthChallengePerformDefaultHandling, null)
        handler(session, task, didReceiveChallenge, completionHandler)
    }

    override fun URLSession(
        session: NSURLSession,
        task: NSURLSessionTask,
        didFinishCollectingMetrics: NSURLSessionTaskMetrics,
    ) {
        load(task)?.collected(didFinishCollectingMetrics)
    }

    override fun URLSession(
        session: NSURLSession,
        task: NSURLSessionTask,
        didCompleteWithError: NSError?,
    ) {
        load(task)?.completed(didCompleteWithError)
        locked { loads.remove(task) }
    }

    private fun load(task: NSURLSessionTask): UrlProtocolLoad? = locked { loads[task] }

    private fun <T> locked(block: () -> T): T {
        lock.lock()
        return try {
            block()
        } finally {
            lock.unlock()
        }
    }
}
