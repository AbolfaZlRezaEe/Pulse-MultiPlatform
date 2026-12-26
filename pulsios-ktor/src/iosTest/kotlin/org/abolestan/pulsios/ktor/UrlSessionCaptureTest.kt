package org.abolestan.pulsios.ktor

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.abolestan.pulsios.Pulsios
import org.abolestan.pulsios.capture.IosUrlSessionCapture
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.model.stream.StreamEventKind
import platform.Foundation.HTTPBody
import platform.Foundation.HTTPBodyStream
import platform.Foundation.HTTPMethod
import platform.Foundation.NSData
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSInputStream
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionTask
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.inputStreamWithData
import platform.Foundation.inputStreamWithFileAtPath
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPBodyStream
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import platform.Foundation.uploadTaskWithRequest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.uuid.Uuid

class UrlSessionCaptureTest {
    private val server = TestServer()
    private val delegate = UrlSessionDelegate()
    private val session = NSURLSession.sessionWithConfiguration(
        configuration = NSURLSessionConfiguration.ephemeralSessionConfiguration().also(IosUrlSessionCapture::install),
        delegate = delegate,
        delegateQueue = null,
    )
    private var status = 0

    init {
        Pulsios.start()
    }

    @AfterTest
    fun tearDown() {
        session.invalidateAndCancel()
        server.stop()
    }

    private fun text(data: NSData): String =
        NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString().orEmpty()

    private fun marker(): String = "id=" + Uuid.random().toString()

    private fun request(
        path: String,
        method: String = "GET",
    ): NSMutableURLRequest = NSMutableURLRequest(uRL = NSURL(string = server.url + path)).apply {
        setHTTPMethod(method)
    }

    private fun data(text: String): NSData = text.encodeToByteArray().let { bytes ->
        bytes.usePinned {
            NSData.create(
                bytes = it.addressOf(0),
                length = bytes.size.toULong(),
            )
        }
    }

    private suspend fun run(start: ((NSData?, String?) -> Unit) -> NSURLSessionTask): String {
        val result = CompletableDeferred<String>()
        start { body, error -> result.complete(error ?: body?.let(::text).orEmpty()) }.resume()
        return withTimeout(20_000) { result.await() }
    }

    private suspend fun load(request: NSMutableURLRequest): String = run { done ->
        session.dataTaskWithRequest(request) { body, response, error ->
            status = (response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
            done(body, error?.localizedDescription)
        }
    }

    @Test
    fun getOutcomeShouldBeRecordedOnceWithMetrics() = runBlocking<Unit> {
        val marker = marker()
        assertEquals("hello world", load(request("/hello?$marker")))

        val task = RecordedTasks.finished(marker).single()
        assertEquals(TaskState.SUCCESS, task.state)
        assertEquals("hello world", RecordedTasks.body(task))
        assertNotNull(task.metrics?.transactions?.single()?.timing?.responseEnd)
    }

    @Test
    fun postBodyOutcomeShouldBeSentAndRecordedRedacted() = runBlocking<Unit> {
        val marker = marker()
        val request = request("/echo?$marker", "POST")
        request.setValue("Bearer header-secret", forHTTPHeaderField = "Authorization")
        request.setValue("application/json", forHTTPHeaderField = "Content-Type")
        request.setHTTPBody(data("""{"password":"body-secret","name":"visible"}"""))

        assertContains(load(request), "visible")
        val task = RecordedTasks.finished(marker).single()
        val stored = task.toString() + RecordedTasks.body(task, isRequest = true)
        assertContains(stored, "visible")
        assertFalse("body-secret" in stored)
        assertFalse("header-secret" in stored)
    }

    @Test
    fun uploadTaskOutcomeShouldKeepTheBody() = runBlocking<Unit> {
        val marker = marker()
        val received = run { done ->
            session.uploadTaskWithRequest(request("/length?$marker", "POST"), fromData = data("uploaded")) { body, _, error ->
                done(body, error?.localizedDescription)
            }
        }

        assertEquals("8", received)
    }

    @Test
    fun largeStreamedBodyOutcomeShouldBeSentWithoutStoredBody() = runBlocking<Unit> {
        val marker = marker()
        val size = 10_000_000
        val request = request("/length?$marker", "POST")
        request.setValue(size.toString(), forHTTPHeaderField = "Content-Length")
        request.setHTTPBodyStream(NSInputStream.inputStreamWithData(data("x".repeat(size))))

        assertEquals(size.toString(), load(request))
        val task = RecordedTasks.finished(marker).single()
        assertEquals(size.toLong(), task.requestBodySize)
        assertNull(task.requestBody)
    }

    @Test
    fun failedBodyStreamOutcomeShouldFailTheCall() = runBlocking<Unit> {
        val marker = marker()
        val request = request("/length?$marker", "POST")
        request.setHTTPBodyStream(NSInputStream.inputStreamWithFileAtPath("/missing-" + marker))

        load(request)

        assertEquals(0, status)
        assertEquals(TaskState.FAILURE, RecordedTasks.finished(marker).single().state)
    }

    @Test
    fun redirectOutcomeShouldRecordEveryHop() = runBlocking<Unit> {
        val marker = marker()
        assertEquals("hello world", load(request("/redirect?$marker")))

        val tasks = RecordedTasks.finished(marker.substringAfter('='), count = 2)
        assertEquals(listOf(200, 302), tasks.map { it.statusCode }.sorted())
    }

    @Test
    fun challengeOutcomeShouldUseTheLastPassedHandler() = runBlocking<Unit> {
        val marker = marker()
        val handled = NSURLSessionConfiguration.ephemeralSessionConfiguration()
        IosUrlSessionCapture.install(handled) { session, task, challenge, completionHandler ->
            delegate.URLSession(session, task, challenge, completionHandler)
        }
        val later = NSURLSessionConfiguration.ephemeralSessionConfiguration().also(IosUrlSessionCapture::install)
        val guarded = NSURLSession.sessionWithConfiguration(later)

        val received = run { done ->
            guarded.dataTaskWithRequest(request("/private?$marker")) { body, _, error ->
                done(body, error?.localizedDescription)
            }
        }

        assertEquals("granted", received)
        assertEquals(1, delegate.challenges)
        assertEquals(200, RecordedTasks.finished(marker).single().statusCode)
        guarded.invalidateAndCancel()
    }

    @Test
    fun cancellationOutcomeShouldRecordError() = runBlocking<Unit> {
        val marker = marker()
        val task = session.dataTaskWithRequest(request("/slow?$marker"))
        task.resume()
        delay(1_000)
        task.cancel()

        val recorded = RecordedTasks.finished(marker).single()
        assertEquals(TaskState.FAILURE, recorded.state)
        assertNotNull(recorded.error)
    }

    @Test
    fun eventStreamOutcomeShouldRecordEvents() = runBlocking<Unit> {
        val marker = marker()
        assertContains(load(request("/events?$marker")), "event2")

        val task = RecordedTasks.finished(marker).single()
        val events = Pulsios.store.streamEvents(task).filter { it.kind == StreamEventKind.MESSAGE }
        assertEquals(listOf("event0", "event1", "event2"), events.map { it.text })
    }

    @Test
    fun unreachableHostOutcomeShouldReachTheCaller() = runBlocking<Unit> {
        load(NSMutableURLRequest(uRL = NSURL(string = "http://127.0.0.1:1/unreachable")))

        assertEquals(0, status)
        assertNotNull(RecordedTasks.finished("unreachable").first().error)
    }
}
