package org.abolestan.pulsios.sample

import kotlin.time.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import org.abolestan.pulsios.capture.LogRecord
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.MetricsRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.TimingRecord
import org.abolestan.pulsios.model.TransactionRecord
import org.abolestan.pulsios.model.TransferSizeRecord

object SampleTraffic {
    private const val JSON_TYPE = "application/json; charset=utf-8"
    private const val REPOSITORY = """{"id":1296269,"name":"Hello-World","full_name":"octocat/Hello-World","private":false,"owner":{"login":"octocat","id":1,"type":"User"},"description":"This your first repo!","fork":false,"forks":9,"language":null,"topics":["octocat","api"],"homepage":"https://github.com","token":"secret-token"}"""

    private const val USER_URL = "https://api.github.com/user"
    private const val USER = """{"name":"Alex","plan":{"seats":"unlimited"}}"""
    private const val SPACING = 3L

    fun fill(recorder: NetworkRecorder) {
        add(recorder, "GET", "https://api.github.com/repos/kean/nuke/labels", 200, REPOSITORY, 160)
        add(recorder, "PATCH", USER_URL, 200, USER, 290)
        decodingFailed(recorder)
        add(recorder, "POST", "https://api.github.com/repos/kean/nuke/issues", 201, """{"number":452}""", 410)
        add(recorder, "PUT", "https://api.github.com/repos/kean/nuke/pulls/452/merge", 200, """{"merged":true}""", 380)
        add(recorder, "GET", "https://api.github.com/repos/kean/nuke/traffic/views?page=1&token=abc", 429, """{"message":"API rate limit exceeded"}""", 50)
        add(recorder, "GET", "https://github.com/repos/kean/nuke", 200, "<html><head><title>Nuke</title></head><body class=\"page\"><!-- body --></body></html>", 1300, "text/html")
        add(recorder, "POST", "https://api.github.com/repos/kean/nuke/dispatches", 500, """{"message":"Server Error"}""", 720)
        val failed = recorder.start(request("GET", "https://objects-origin.githubusercontent.com/github-production-release-asset"))
        recorder.complete(
            failed,
            TaskCompletion(
                error = ErrorRecord(
                    domain = "NSURLErrorDomain",
                    code = -1001,
                    description = "The request timed out.",
                    shortDescription = "Timed Out",
                ),
            ),
        )
        recorder.start(request("GET", "https://api.github.com/repos/kean/pulse/releases"))
        log(recorder, LogLevel.INFO, "application", "UIApplication.didFinishLaunching")
        log(recorder, LogLevel.WARNING, "auth", "Token will expire in 60 seconds")
        log(recorder, LogLevel.ERROR, "auth", "Failed to refresh the session")
    }

    private fun decodingFailed(recorder: NetworkRecorder) = recorder.decodingFailed(
        method = "PATCH",
        url = USER_URL,
        cause = SerializationException(
            "Unexpected JSON token at offset 32: Failed to parse type 'int' for input 'unlimited' at path: \$.plan.seats",
        ),
    )

    private fun log(
        recorder: NetworkRecorder,
        level: LogLevel,
        label: String,
        text: String,
    ) = recorder.log(
        LogRecord(
            level = level,
            label = label,
            text = text,
            metadata = mapOf("screen" to label),
            callSite = Throwable(),
        ),
    )

    private fun request(
        method: String,
        url: String,
    ): RequestRecord = RequestRecord(
        url = url,
        method = method,
        headers = mapOf(
            "Accept" to "application/vnd.github+json",
            "Accept-Encoding" to "gzip",
            "Authorization" to "Bearer secret",
            "Content-Type" to "application/json",
            "User-Agent" to "Pulsios Demo/2.0",
        ),
    )

    private fun add(
        recorder: NetworkRecorder,
        method: String,
        url: String,
        status: Int,
        body: String,
        duration: Long,
        contentType: String = JSON_TYPE,
    ) {
        val request = request(method, url)
        val response = ResponseRecord(
            statusCode = status,
            headers = mapOf(
                "Cache-Control" to "no-store",
                "Content-Type" to contentType,
                "Set-Cookie" to "session=abc; Path=/; HttpOnly",
            ),
        )
        runBlocking { delay(SPACING) }
        val start = Clock.System.now().toEpochMilliseconds()
        val id = recorder.start(request)
        val sent = if (method == "GET") null else """{"name":"ImageKit","private":false,"password":"hunter2"}""".encodeToByteArray()
        val received = body.encodeToByteArray()
        recorder.complete(
            id,
            TaskCompletion(
                response = response,
                currentRequest = request,
                requestBody = sent,
                responseBody = received,
                metrics = MetricsRecord(
                    taskStart = start,
                    taskEnd = start + duration,
                    transactions = listOf(
                        TransactionRecord(
                            request = request,
                            response = response,
                            timing = TimingRecord(
                                fetchStart = start + duration / 100,
                                domainLookupStart = start + duration / 100,
                                domainLookupEnd = start + duration / 50,
                                connectStart = start + duration / 50,
                                secureConnectionStart = start + duration / 20,
                                secureConnectionEnd = start + duration / 10,
                                connectEnd = start + duration / 10,
                                requestStart = start + duration / 10,
                                requestEnd = start + duration / 8,
                                responseStart = start + duration * 4 / 5,
                                responseEnd = start + duration,
                            ),
                            transferSize = TransferSizeRecord(
                                requestHeaderBytesSent = 155,
                                requestBodyBytesBeforeEncoding = sent?.size?.toLong() ?: 0,
                                requestBodyBytesSent = sent?.size?.toLong() ?: 0,
                                responseHeaderBytesReceived = 115,
                                responseBodyBytesReceived = received.size.toLong(),
                                responseBodyBytesAfterDecoding = received.size.toLong(),
                            ),
                            networkProtocol = "h2",
                            remoteAddress = "140.82.121.6",
                            remotePort = 443,
                            tlsCipherSuite = "TLS_AES_128_GCM_SHA256",
                            tlsVersion = "TLSv1.3",
                        ),
                    ),
                ),
            ),
        )
    }
}
