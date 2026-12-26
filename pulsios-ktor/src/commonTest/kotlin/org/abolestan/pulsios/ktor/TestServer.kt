package org.abolestan.pulsios.ktor

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.response.respondBytesWriter
import io.ktor.utils.io.writeStringUtf8
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

class TestServer {
    private companion object {
        const val HOST = "127.0.0.1"
        const val SLOW_DELAY = 5_000L
        const val EVENT_DELAY = 300L
        const val CHUNK = 10_000
        const val LARGE_CHUNKS = 1_000
        val PACKED = byteArrayOf(31, -117, 8, 0, 0, 0, 0, 0, 2, -1, 75, -50, -49, 45, 40, 74, 45, 46, 78, 77, 81, 40, 73, -83, 40, 1, 0, -62, 24, -40, -40, 15, 0, 0, 0)
    }

    private val attempts = mutableSetOf<String>()

    private val server = embeddedServer(
        factory = CIO,
        host = HOST,
        port = 0,
    ) {
        install(WebSockets)
        routing {
            post("/echo") {
                call.response.header(HttpHeaders.SetCookie, "session=cookie-secret")
                call.respondText(
                    text = """{"access_token":"server-secret","echo":${call.receiveText()}}""",
                    contentType = ContentType.Application.Json,
                )
            }
            get("/private") {
                if (call.request.headers[HttpHeaders.Authorization] == "Basic dXNlcjpwYXNz") {
                    call.respondText("granted")
                } else {
                    call.response.header(HttpHeaders.WWWAuthenticate, "Basic realm=\"test\"")
                    call.respondText("denied", status = HttpStatusCode.Unauthorized)
                }
            }
            post("/length") { call.respondText(call.receiveText().length.toString()) }
            get("/hello") { call.respondText("hello world") }
            get("/redirect") { call.respondRedirect("/hello?from=" + call.request.queryParameters["id"]) }
            get("/missing") { call.respondText("nothing", status = HttpStatusCode.NotFound) }
            get("/flaky") {
                val id = call.request.queryParameters["id"].orEmpty()
                if (attempts.add(id)) {
                    call.respondText("busy", status = HttpStatusCode.ServiceUnavailable)
                } else {
                    call.respondText("recovered")
                }
            }
            get("/slow") {
                delay(SLOW_DELAY)
                call.respondText("late")
            }
            get("/large") {
                call.respondBytesWriter { repeat(LARGE_CHUNKS) { writeStringUtf8("x".repeat(CHUNK)) } }
            }
            get("/events") {
                call.respondBytesWriter(ContentType.Text.EventStream) {
                    repeat(3) {
                        writeStringUtf8("data: event$it\n\n")
                        flush()
                        delay(EVENT_DELAY)
                    }
                }
            }
            get("/gzip") {
                call.response.header(HttpHeaders.ContentEncoding, "gzip")
                call.respondBytes(PACKED, ContentType.Text.Plain)
            }
            webSocket("/socket") {
                for (frame in incoming) {
                    if (frame is Frame.Text) send(Frame.Text("echo " + frame.readText()))
                }
            }
        }
    }

    val url: String

    init {
        server.start()
        url = "http://$HOST:" + runBlocking { server.engine.resolvedConnectors().first().port }
    }

    fun stop() = server.stop(0, 0)
}
