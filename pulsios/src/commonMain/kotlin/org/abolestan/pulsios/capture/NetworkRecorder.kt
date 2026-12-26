package org.abolestan.pulsios.capture

import org.abolestan.pulsios.InternalPulsiosApi
import org.abolestan.pulsios.format.textOrNull
import org.abolestan.pulsios.model.BodyRecord
import org.abolestan.pulsios.model.DecodingErrorRecord
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.MetricsRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.model.stream.StreamProtocol
import org.abolestan.pulsios.model.stream.StreamSummary
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.redaction.Redactor
import org.abolestan.pulsios.store.InspectorStore
import org.abolestan.pulsios.stream.StreamEvent
import kotlin.io.encoding.Base64
import kotlin.time.Clock

/**
 * Writes network requests and logs into an [InspectorStore], redacting them first. The client integrations use it; use it
 * directly only for a client they do not cover. Every function returns at once and the work runs on the store's thread.
 *
 * Unlike `Pulsios`, it does not start Pulsios: get it from `Pulsios.recorder` after `Pulsios.start()`.
 */
@InternalPulsiosApi
class NetworkRecorder internal constructor(
    private val store: InspectorStore,
    private val redactor: Redactor,
) {
    internal constructor(store: InspectorStore) : this(store, Redactor())

    private companion object {
        const val REQUEST_SUFFIX = ".request"
        const val RESPONSE_SUFFIX = ".response"
        const val STATUS_ERROR_THRESHOLD = 400
        const val MESSAGE_LENGTH_LIMIT = 200_000
        const val DECODING_FAILED = "Decoding Failed"
    }

    private val decodingErrorParser = DecodingErrorParser()
    private val bodyDecoder = BodyDecoder(store.configuration.bodySizeLimit)
    private val pendingDecodingErrors = mutableMapOf<String, DecodingErrorRecord>()

    /** The largest body in bytes that is stored. */
    val bodySizeLimit: Long = store.configuration.bodySizeLimit
    /** The largest stream event payload in bytes. Longer payloads are cut. */
    val streamPayloadLimit: Long = store.configuration.streamPayloadLimit

    /**
     * Records the start of a request.
     *
     * @param request the request as it is sent.
     * @param taskType the kind of task.
     * @return the id to pass to the other functions.
     */
    fun start(
        request: RequestRecord,
        taskType: TaskType = TaskType.DATA,
    ): String {
        val id = store.newId()
        val createdAt = now()
        store.addTask {
            NetworkTaskRecord(
                id = id,
                sessionId = store.currentSessionId,
                createdAt = createdAt,
                taskType = taskType,
                originalRequest = redactor.request(request),
            )
        }
        return id
    }

    /**
     * Updates the progress of a running request.
     *
     * @param id the id from [start].
     * @param completed bytes done.
     * @param total bytes expected.
     */
    fun progress(
        id: String,
        completed: Long,
        total: Long,
    ) = store.updateProgress(id, completed, total)

    /**
     * Turns a request into a stream, so that events can be added to it.
     *
     * @param id the id from [start].
     * @param protocol the stream protocol.
     * @param response the response that opened the stream, if known.
     */
    fun openStream(
        id: String,
        protocol: StreamProtocol,
        response: ResponseRecord? = null,
    ) = store.updateTask(id) { task ->
        task.copy(
            response = response?.let(redactor::response) ?: task.response,
            stream = StreamSummary(protocol),
        )
    }

    /**
     * Adds events to a stream opened with [openStream]; they are ignored otherwise.
     *
     * @param id the id from [start].
     * @param events builds the events, on the store's thread.
     */
    fun streamEvents(
        id: String,
        events: () -> List<StreamEvent>,
    ) {
        val createdAt = now()
        store.addStreamEvents(id) { firstIndex ->
            events().mapIndexed { offset, event ->
                record(
                    event = event,
                    index = firstIndex + offset,
                    createdAt = createdAt,
                )
            }
        }
    }

    /**
     * Records the end of a request. It fails if [completion] has an error or a status code of 400 or higher.
     *
     * @param id the id from [start].
     * @param completion the result.
     */
    fun complete(
        id: String,
        completion: TaskCompletion,
    ) = complete(id) { completion }

    /**
     * Same as the other `complete`, but builds the result on the store's thread.
     *
     * @param id the id from [start].
     * @param completion builds the result.
     */
    fun complete(
        id: String,
        completion: () -> TaskCompletion,
    ) {
        val finishedAt = now()
        store.updateTask(id) { task -> completed(task, completion(), finishedAt) }
    }

    /**
     * Records a log message.
     *
     * @param record the message.
     */
    fun log(record: LogRecord) {
        val id = store.newId()
        val createdAt = now()
        store.addMessage {
            val location = (record.callSite ?: record.throwable)?.let(::sourceLocation)
            LogMessageRecord(
                id = id,
                sessionId = store.currentSessionId,
                createdAt = createdAt,
                level = record.level,
                label = record.label,
                text = redactor.text(text(record).take(MESSAGE_LENGTH_LIMIT)),
                file = location?.file.orEmpty(),
                function = location?.function.orEmpty(),
                line = location?.line ?: 0,
                metadata = redactor.metadata(record.metadata),
            )
        }
    }

    /**
     * Attaches a decoding error to the newest matching request. See `Pulsios.reportDecodingFailure`.
     *
     * @param method the HTTP method.
     * @param url the full URL.
     * @param cause the decoding exception.
     */
    fun decodingFailed(
        method: String,
        url: String,
        cause: Throwable,
    ) = store.execute {
        val redactedUrl = redactor.url(url)
        val task = store.latestTask { it.method.equals(method, ignoreCase = true) && it.url == redactedUrl }
            ?: return@execute
        val parsed = decodingErrorParser.parse(cause)
        val error = parsed.copy(description = redactor.text(parsed.description))
        if (task.state == TaskState.PENDING) {
            pendingDecodingErrors[task.id] = error
        } else {
            store.updateTaskNow(task.failedDecoding(error))
        }
    }

    private fun text(record: LogRecord): String {
        val trace = record.throwable?.stackTraceToString() ?: return record.text
        return if (record.text.isEmpty()) trace else record.text + "\n" + trace
    }

    private fun NetworkTaskRecord.failedDecoding(decodingError: DecodingErrorRecord): NetworkTaskRecord = copy(
        state = TaskState.FAILURE,
        error = ErrorRecord(
            domain = DecodingErrorRecord.DOMAIN,
            code = decodingError.kind.code,
            description = decodingError.toString(),
            shortDescription = DECODING_FAILED,
            decodingError = decodingError,
        ),
    )

    private fun completed(
        task: NetworkTaskRecord,
        completion: TaskCompletion,
        finishedAt: Long,
    ): NetworkTaskRecord {
        val response = completion.response?.let(redactor::response)
        val currentRequest = completion.currentRequest?.let(redactor::request)
        val requestData = bodyDecoder.decode(
            data = completion.requestBody,
            headers = (completion.currentRequest ?: task.originalRequest).headers,
        )?.takeIf { it.isNotEmpty() }
        val responseData = bodyDecoder.decode(
            data = completion.responseBody,
            headers = completion.response?.headers.orEmpty(),
        )?.takeIf { it.isNotEmpty() }
        val requestBody = saveBody(
            task = task,
            suffix = REQUEST_SUFFIX,
            data = requestData,
            contentType = currentRequest?.contentType ?: task.originalRequest.contentType,
        )
        val responseBody = saveBody(
            task = task,
            suffix = RESPONSE_SUFFIX,
            data = responseData,
            contentType = response?.contentType,
        )
        val isFailure = completion.error != null || (response?.statusCode ?: 0) >= STATUS_ERROR_THRESHOLD
        val finished = task.copy(
            state = if (isFailure) TaskState.FAILURE else TaskState.SUCCESS,
            response = response ?: task.response,
            currentRequest = currentRequest,
            error = completion.error?.let {
                it.copy(
                    description = redactor.text(it.description),
                    shortDescription = redactor.text(it.shortDescription),
                )
            },
            durationMillis = completion.metrics?.let { it.taskEnd - it.taskStart }
                ?: (finishedAt - task.createdAt),
            requestBody = requestBody,
            requestBodySize = requestData?.size?.toLong() ?: completion.requestBodySize,
            responseBody = responseBody,
            responseBodySize = responseData?.size?.toLong() ?: completion.responseBodySize,
            metrics = completion.metrics?.let { redacted(it, responseData?.size?.toLong()) },
            isFromCache = completion.isFromCache,
        )
        val decodingError = pendingDecodingErrors.remove(task.id) ?: return finished
        return if (isFailure) finished else finished.failedDecoding(decodingError)
    }

    private fun record(
        event: StreamEvent,
        index: Long,
        createdAt: Long,
    ): StreamEventRecord {
        val limit = streamPayloadLimit.toInt()
        val payload = if (event.payload.size > limit) event.payload.copyOf(limit) else event.payload
        val redacted = redactor.body(payload, null)
        val text = if (event.isBinary) textOrNull(redacted) else redacted.decodeToString()
        return StreamEventRecord(
            index = index,
            createdAt = createdAt,
            kind = event.kind,
            direction = event.direction,
            name = redactor.text(event.name),
            text = text.orEmpty(),
            binary = if (text == null) Base64.encode(redacted) else null,
            size = event.size,
            attributes = event.attributes.mapValues { redactor.text(it.value) },
            isTruncated = event.isTruncated || event.payload.size > limit,
        )
    }

    private fun redacted(
        metrics: MetricsRecord,
        decodedSize: Long?,
    ): MetricsRecord {
        val lastIndex = metrics.transactions.lastIndex
        return metrics.copy(
            transactions = metrics.transactions.mapIndexed { index, transaction ->
                val transferSize = transaction.transferSize
                transaction.copy(
                    request = redactor.request(transaction.request),
                    response = transaction.response?.let(redactor::response),
                    transferSize = if (
                        index == lastIndex &&
                        decodedSize != null &&
                        decodedSize > transferSize.responseBodyBytesAfterDecoding
                    ) {
                        transferSize.copy(responseBodyBytesAfterDecoding = decodedSize)
                    } else {
                        transferSize
                    },
                )
            },
        )
    }

    private fun saveBody(
        task: NetworkTaskRecord,
        suffix: String,
        data: ByteArray?,
        contentType: String?,
    ): BodyRecord? {
        if (data == null || data.isEmpty() || data.size > bodySizeLimit) return null
        val redacted = redactor.body(data, contentType)
        val fileName = task.id + suffix
        if (runCatching { store.writeBody(task.sessionId, fileName, redacted) }.isFailure) return null
        return BodyRecord(
            fileName = fileName,
            size = redacted.size.toLong(),
            contentType = contentType,
        )
    }

    private fun now(): Long = Clock.System.now().toEpochMilliseconds()
}
