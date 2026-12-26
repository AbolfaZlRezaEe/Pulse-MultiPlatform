package org.abolestan.pulsios.remote

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.IOException
import org.abolestan.pulsios.export.streamTranscript
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.store.InspectorEvent
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

internal class RemoteConnection(
    private val channel: RemoteChannel,
    private val readBody: (sessionId: String, fileName: String?) -> ByteArray?,
    private val streamEvents: (NetworkTaskRecord) -> List<StreamEventRecord>,
) {
    private companion object {
        const val OPEN_ON_MAC_VERSION = 4
        val HANDSHAKE_TIMEOUT = 10.seconds
        val PING_INTERVAL = 2.seconds
        val PING_TIMEOUT = 5.seconds
    }

    private val encoder = RemoteEncoder()
    private val packets = RemotePacketReader()
    private val writing = Mutex()
    private var pingedAt: TimeSource.Monotonic.ValueTimeMark? = null
    var isPaused = true
        private set

    suspend fun run(
        deviceId: String,
        session: SessionRecord,
        onConnected: (Boolean) -> Unit,
        onResumed: suspend (RemoteConnection) -> Unit,
    ) = coroutineScope {
        val hello = CompletableDeferred<Boolean>()
        launch { receive(hello, onResumed) }
        write(encoder.hello(deviceId, session))
        onConnected(withTimeoutOrNull(HANDSHAKE_TIMEOUT) { hello.await() } ?: throw IOException("No answer from the server"))
        while (true) {
            write(encoder.packet(RemoteCode.PING))
            delay(PING_INTERVAL)
            if (pingedAt?.let { it.elapsedNow() > PING_TIMEOUT } == true) throw IOException("No ping from the server")
        }
    }

    suspend fun send(event: InspectorEvent) = write(
        when (event) {
            is InspectorEvent.MessageStored -> encoder.messageStored(event.message)
            is InspectorEvent.TaskCreated -> encoder.taskCreated(event.task)
            is InspectorEvent.TaskProgress -> encoder.taskProgress(event.task)
            is InspectorEvent.TaskCompleted -> encoder.taskCompleted(
                task = event.task,
                requestBody = body(event.task, true),
                responseBody = body(event.task, false),
            )
        },
    )

    suspend fun open(message: LogMessageRecord) = write(encoder.openMessage(message))

    suspend fun open(task: NetworkTaskRecord) = write(
        encoder.openTask(
            task = task,
            requestBody = body(task, true),
            responseBody = body(task, false),
        ),
    )

    private suspend fun CoroutineScope.receive(
        hello: CompletableDeferred<Boolean>,
        onResumed: suspend (RemoteConnection) -> Unit,
    ) {
        while (true) {
            packets.append(channel.read() ?: throw IOException("Connection closed"))
            while (true) {
                val packet = packets.next() ?: break
                when (packet.code) {
                    RemoteCode.SERVER_HELLO -> hello.complete(isOpenSupported(packet.body))
                    RemoteCode.PAUSE -> isPaused = true
                    RemoteCode.RESUME -> {
                        isPaused = false
                        launch { onResumed(this@RemoteConnection) }
                    }
                    RemoteCode.PING -> pingedAt = TimeSource.Monotonic.markNow()
                }
            }
        }
    }

    private fun isOpenSupported(body: ByteArray): Boolean = runCatching {
        val version = Json.parseToJsonElement(body.decodeToString()).jsonObject.getValue("version").jsonPrimitive.content
        version.substringBefore('.').toInt() >= OPEN_ON_MAC_VERSION
    }.getOrDefault(false)

    private suspend fun write(data: ByteArray) = writing.withLock {
        try {
            channel.write(data)
        } catch (_: IOException) {
            channel.close()
        }
    }

    private fun body(
        task: NetworkTaskRecord,
        isRequest: Boolean,
    ): ByteArray? {
        val body = if (isRequest) task.requestBody else task.responseBody
        if (body != null || isRequest || task.stream == null) return readBody(task.sessionId, body?.fileName)
        return streamTranscript(streamEvents(task)).text.encodeToByteArray()
    }
}
