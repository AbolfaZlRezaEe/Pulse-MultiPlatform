package org.abolestan.pulsios.export

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.format.formatIsoDate
import org.abolestan.pulsios.format.isTextual
import org.abolestan.pulsios.format.statusReason
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.model.stream.StreamProtocol
import kotlin.io.encoding.Base64

internal class HarExporter(
    private val readBody: (NetworkTaskRecord, Boolean) -> ByteArray?,
    private val streamEvents: (NetworkTaskRecord) -> List<StreamEventRecord>,
) {
    private companion object {
        const val VERSION = "1.2"
        const val CREATOR = "Network Inspector HAR generation tool"
        const val CREATOR_VERSION = "0.1"
        const val DEFAULT_PROTOCOL = "HTTP/1.1"
        const val UNKNOWN = -1L
        const val MILLIS = 1000.0
        const val TEXT_OPCODE = 1
        const val BINARY_OPCODE = 2
    }

    fun export(tasks: List<NetworkTaskRecord>): String = buildJsonObject {
        putJsonObject("log") {
            put("version", VERSION)
            putJsonObject("creator") {
                put("name", CREATOR)
                put("version", CREATOR_VERSION)
            }
            putJsonArray("pages") {
                tasks.groupBy { UrlParts(it.url).host }.forEach { (host, items) ->
                    addJsonObject {
                        put("startedDateTime", formatIsoDate(items.minOf { it.createdAt }))
                        put("id", host)
                        put("title", host)
                        putJsonObject("pageTimings") {
                            put("onContentLoad", UNKNOWN)
                            put("onLoad", UNKNOWN)
                        }
                    }
                }
            }
            putJsonArray("entries") {
                tasks.sortedBy { it.createdAt }.forEach { task -> addJsonObject { entry(task) } }
            }
        }
    }.toString()

    private fun JsonObjectBuilder.entry(task: NetworkTaskRecord) {
        val request = task.currentRequest ?: task.originalRequest
        val transaction = task.metrics?.transactions?.lastOrNull()
        val protocol = transaction?.networkProtocol ?: DEFAULT_PROTOCOL
        put("pageref", UrlParts(task.url).host)
        put("startedDateTime", formatIsoDate(task.createdAt))
        put("time", task.durationMillis)
        putJsonObject("request") {
            put("method", request.method)
            put("url", request.url)
            put("httpVersion", protocol)
            put("cookies", cookies(request.headers, "cookie"))
            put("headers", pairs(request.headers.toList()))
            put("queryString", pairs(UrlParts(request.url).queryItems))
            readBody(task, true)?.takeIf { isTextual(it) }?.let { body ->
                putJsonObject("postData") {
                    put("mimeType", request.contentType.orEmpty())
                    put("text", body.decodeToString())
                }
            }
            put("headersSize", UNKNOWN)
            put("bodySize", task.requestBodySize)
        }
        putJsonObject("response") {
            val headers = task.response?.headers.orEmpty()
            put("status", task.statusCode)
            put("statusText", if (task.response == null) "" else statusReason(task.statusCode))
            put("httpVersion", protocol)
            put("cookies", cookies(headers, "set-cookie"))
            put("headers", pairs(headers.toList()))
            putJsonObject("content") {
                put("size", task.responseBodySize)
                put("mimeType", task.response?.contentType.orEmpty())
                readBody(task, false)?.let { body ->
                    if (isTextual(body)) {
                        put("text", body.decodeToString())
                    } else {
                        put("text", Base64.encode(body))
                        put("encoding", "base64")
                    }
                }
            }
            put("redirectURL", headers.entries.firstOrNull { it.key.equals("location", true) }?.value.orEmpty())
            put("headersSize", UNKNOWN)
            put("bodySize", task.responseBodySize)
        }
        putJsonObject("cache") {}
        putJsonObject("timings") {
            val timing = transaction?.timing
            put("blocked", between(task.metrics?.taskStart, timing?.fetchStart))
            put("dns", between(timing?.domainLookupStart, timing?.domainLookupEnd))
            put("connect", between(timing?.connectStart, timing?.connectEnd))
            put("send", between(timing?.requestStart, timing?.requestEnd))
            put("wait", between(timing?.requestEnd, timing?.responseStart))
            put("receive", between(timing?.responseStart, timing?.responseEnd))
            put("ssl", between(timing?.secureConnectionStart, timing?.secureConnectionEnd))
        }
        transaction?.remoteAddress?.let { put("serverIPAddress", it) }
        transaction?.localPort?.takeIf { it > 0 }?.let { put("connection", it.toString()) }
        if (task.stream != null) stream(task, streamEvents(task))
    }

    private fun JsonObjectBuilder.stream(
        task: NetworkTaskRecord,
        events: List<StreamEventRecord>,
    ) {
        if (task.stream?.protocol == StreamProtocol.SERVER_SENT_EVENTS) {
            putJsonArray("_eventSourceMessages") {
                events.filter { it.kind == StreamEventKind.MESSAGE }.forEach { event ->
                    addJsonObject {
                        put("time", event.createdAt / MILLIS)
                        put("eventName", event.name)
                        put("eventId", event.attributes[StreamAttribute.ID].orEmpty())
                        put("data", event.text)
                    }
                }
            }
            return
        }
        putJsonArray("_webSocketMessages") {
            events.filter { it.direction != StreamDirection.LOCAL }.forEach { event ->
                addJsonObject {
                    put("type", if (event.direction == StreamDirection.SENT) "send" else "receive")
                    put("time", event.createdAt / MILLIS)
                    put("opcode", if (event.binary == null) TEXT_OPCODE else BINARY_OPCODE)
                    put("data", event.binary ?: event.text.ifEmpty { event.title })
                }
            }
        }
    }

    private fun between(
        start: Long?,
        end: Long?,
    ): Long = if (start == null || end == null) UNKNOWN else end - start

    private fun pairs(values: List<Pair<String, String>>): JsonArray = buildJsonArray {
        values.forEach { (name, value) ->
            addJsonObject {
                put("name", name)
                put("value", value)
            }
        }
    }

    private fun cookies(
        headers: Map<String, String>,
        header: String,
    ): JsonArray {
        val value = headers.entries.firstOrNull { it.key.equals(header, true) }?.value
        return pairs(
            value?.split(';')?.filter { '=' in it }?.map {
                it.substringBefore('=').trim() to it.substringAfter('=').trim()
            }.orEmpty(),
        )
    }
}
