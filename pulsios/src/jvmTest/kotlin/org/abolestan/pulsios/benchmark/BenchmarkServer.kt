package org.abolestan.pulsios.benchmark

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.Executors

class BenchmarkServer(
    small: ByteArray,
    large: ByteArray,
    private val events: Int,
) {
    private val executor = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

    init {
        server.executor = executor
        listOf("/small" to small, "/large" to large).forEach { (path, data) ->
            server.createContext(path) { exchange ->
                exchange.requestBody.use { it.readBytes() }
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, data.size.toLong())
                exchange.responseBody.use { it.write(data) }
            }
        }
        server.createContext("/stream") { exchange ->
            exchange.responseHeaders.add("Content-Type", "text/event-stream")
            exchange.sendResponseHeaders(200, 0)
            exchange.responseBody.use { output ->
                repeat(events) {
                    output.write("data: {\"at\":${System.nanoTime()},\"token\":\"x\"}\n\n".encodeToByteArray())
                    output.flush()
                    Thread.sleep(1)
                }
            }
        }
        server.start()
    }

    fun url(path: String): String = "http://127.0.0.1:${server.address.port}$path"

    fun stop() {
        server.stop(0)
        executor.shutdownNow()
    }
}
