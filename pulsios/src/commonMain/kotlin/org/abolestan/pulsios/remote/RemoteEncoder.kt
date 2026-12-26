package org.abolestan.pulsios.remote

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okio.Buffer
import org.abolestan.pulsios.archive.DecodingErrorJson
import org.abolestan.pulsios.archive.PulseFormat
import org.abolestan.pulsios.archive.TlsCodes
import org.abolestan.pulsios.archive.appInfo
import org.abolestan.pulsios.archive.deviceInfo
import org.abolestan.pulsios.compression.LzfseEncoder
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.MetricsRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.TransactionRecord
import kotlin.io.encoding.Base64

/** Encodes records in the Pulse remote logging format. */
internal class RemoteEncoder {
    companion object {
        const val OPEN_MESSAGE = "openMessageDetails"
        const val OPEN_TASK = "openTaskDetails"
        private const val PROTOCOL_VERSION = "4.0.0"
        private const val REQUEST_OPTIONS = 15
        private const val REQUEST_TIMEOUT = 60
        private const val MILLIS = 1000.0
        private val EMPTY_BODY = "{}".encodeToByteArray()
    }

    private val encoder = LzfseEncoder()
    private var messageId = 0

    fun packet(
        code: Int,
        body: ByteArray = EMPTY_BODY,
    ): ByteArray {
        val compressed = encoder.encode(body)
        return Buffer()
            .writeByte(code)
            .writeInt(compressed.size)
            .write(compressed)
            .readByteArray()
    }

    fun hello(
        deviceId: String,
        session: SessionRecord,
    ): ByteArray = packet(
        RemoteCode.CLIENT_HELLO,
        buildJsonObject {
            put("version", PROTOCOL_VERSION)
            put("deviceId", deviceId)
            put("deviceInfo", deviceInfo(session))
            put("appInfo", appInfo(session))
            putJsonObject("session") {
                put("id", session.id)
                put("startDate", PulseFormat.date(session.createdAt))
            }
        }.bytes(),
    )

    fun messageStored(message: LogMessageRecord): ByteArray =
        packet(RemoteCode.MESSAGE_STORED, message(message).bytes())

    fun taskCreated(task: NetworkTaskRecord): ByteArray =
        packet(RemoteCode.TASK_CREATED, buildJsonObject { common(task) }.bytes())

    fun taskProgress(task: NetworkTaskRecord): ByteArray = packet(
        RemoteCode.TASK_PROGRESS,
        buildJsonObject {
            put("taskId", task.id)
            put("url", task.url)
            put("completedUnitCount", task.completedUnitCount)
            put("totalUnitCount", task.totalUnitCount)
        }.bytes(),
    )

    fun taskCompleted(
        task: NetworkTaskRecord,
        requestBody: ByteArray?,
        responseBody: ByteArray?,
    ): ByteArray {
        val message = completed(task).bytes()
        val request = requestBody ?: ByteArray(0)
        val response = responseBody ?: ByteArray(0)
        val body = Buffer()
            .writeInt(message.size)
            .writeInt(request.size)
            .writeInt(response.size)
            .write(message)
            .write(request)
            .write(response)
            .readByteArray()
        return packet(RemoteCode.TASK_COMPLETED, body)
    }

    fun openMessage(message: LogMessageRecord): ByteArray = open(OPEN_MESSAGE, message(message))

    fun openTask(
        task: NetworkTaskRecord,
        requestBody: ByteArray?,
        responseBody: ByteArray?,
    ): ByteArray {
        val bodies = buildJsonObject {
            requestBody?.let { put("requestBody", Base64.encode(it)) }
            responseBody?.let { put("responseBody", Base64.encode(it)) }
        }
        return open(OPEN_TASK, JsonObject(completed(task) + bodies))
    }

    private fun open(
        path: String,
        payload: JsonObject,
    ): ByteArray {
        val pathData = buildJsonObject { putJsonObject(path) {} }.bytes()
        val data = payload.bytes()
        val body = Buffer()
            .writeInt(messageId++)
            .writeByte(0)
            .writeInt(pathData.size)
            .writeInt(data.size)
            .write(pathData)
            .write(data)
            .readByteArray()
        return packet(RemoteCode.MESSAGE, body)
    }

    private fun message(message: LogMessageRecord): JsonObject = buildJsonObject {
        put("createdAt", PulseFormat.date(message.createdAt))
        put("label", message.label)
        put("level", PulseFormat.level(message.level))
        put("message", message.text)
        put("metadata", strings(message.metadata))
        put("file", message.file)
        put("function", message.function)
        put("line", message.line)
        put("session", message.sessionId)
    }

    private fun JsonObjectBuilder.common(task: NetworkTaskRecord) {
        put("taskId", task.id)
        put("taskType", PulseFormat.taskType(task.taskType))
        put("createdAt", PulseFormat.date(task.createdAt))
        put("originalRequest", request(task.originalRequest))
        task.currentRequest?.let { put("currentRequest", request(it)) }
        put("session", task.sessionId)
    }

    private fun completed(task: NetworkTaskRecord): JsonObject = buildJsonObject {
        common(task)
        task.response?.let { put("response", response(it)) }
        task.error?.let { error ->
            putJsonObject("error") {
                put("code", error.code)
                put("domain", error.domain)
                put("debugDescription", error.description)
                error.decodingError?.let { put("underlyingError", DecodingErrorJson.encode(it)) }
            }
        }
        put("metrics", metrics(task))
    }

    private fun metrics(task: NetworkTaskRecord): JsonObject {
        val metrics = task.metrics ?: MetricsRecord(
            taskStart = task.createdAt,
            taskEnd = task.createdAt + task.durationMillis,
        )
        return buildJsonObject {
            putJsonObject("taskInterval") {
                put("start", PulseFormat.date(metrics.taskStart))
                put("duration", (metrics.taskEnd - metrics.taskStart).coerceAtLeast(0) / MILLIS)
            }
            put("redirectCount", metrics.redirectCount)
            put("transactions", JsonArray(metrics.transactions.map(::transaction)))
        }
    }

    private fun request(request: RequestRecord): JsonObject = buildJsonObject {
        put("url", request.url)
        put("httpMethod", request.method)
        put("headers", strings(request.headers))
        put("rawCachePolicy", 0)
        put("timeout", REQUEST_TIMEOUT)
        put("options", REQUEST_OPTIONS)
    }

    private fun response(response: ResponseRecord): JsonObject = buildJsonObject {
        put("statusCode", response.statusCode)
        put("headers", strings(response.headers))
    }

    private fun transaction(transaction: TransactionRecord): JsonObject = buildJsonObject {
        val transfer = transaction.transferSize
        val timing = transaction.timing
        put("type", PulseFormat.fetchType(transaction.fetchType))
        put("request", request(transaction.request))
        transaction.response?.let { put("response", response(it)) }
        put(
            "transferSize",
            numbers(
                transfer.requestHeaderBytesSent,
                transfer.requestBodyBytesBeforeEncoding,
                transfer.requestBodyBytesSent,
                transfer.responseHeaderBytesReceived,
                transfer.responseBodyBytesReceived,
                transfer.responseBodyBytesAfterDecoding,
            ),
        )
        put(
            "timing",
            dates(
                timing.fetchStart,
                timing.domainLookupStart,
                timing.domainLookupEnd,
                timing.connectStart,
                timing.secureConnectionStart,
                timing.secureConnectionEnd,
                timing.connectEnd,
                timing.requestStart,
                timing.requestEnd,
                timing.responseStart,
                timing.responseEnd,
            ),
        )
        put("conditions", conditions(transaction))
        transaction.networkProtocol?.let { put("networkProtocol", it) }
        transaction.localAddress?.let { put("localAddress", it) }
        transaction.remoteAddress?.let { put("remoteAddress", it) }
        put("localPort", transaction.localPort)
        put("remotePort", transaction.remotePort)
        TlsCodes.version(transaction.tlsVersion).takeIf { it != 0L }?.let { put("tlsVersion", it) }
        TlsCodes.suite(transaction.tlsCipherSuite).takeIf { it != 0L }?.let { put("tlsSuite", it) }
    }

    private fun conditions(transaction: TransactionRecord): Int = listOf(
        transaction.isProxyConnection,
        transaction.isReusedConnection,
        transaction.isCellular,
        transaction.isExpensive,
        transaction.isConstrained,
        transaction.isMultipath,
    ).foldIndexed(0) { index, value, isOn -> if (isOn) value or (1 shl index) else value }

    private fun numbers(vararg values: Long): JsonArray = JsonArray(values.map(::JsonPrimitive))

    private fun dates(vararg values: Long?): JsonArray =
        JsonArray(values.map { if (it == null) JsonNull else JsonPrimitive(PulseFormat.date(it)) })

    private fun strings(values: Map<String, String>): JsonObject = JsonObject(values.mapValues { JsonPrimitive(it.value) })

    private fun JsonElement.bytes(): ByteArray = toString().encodeToByteArray()
}
