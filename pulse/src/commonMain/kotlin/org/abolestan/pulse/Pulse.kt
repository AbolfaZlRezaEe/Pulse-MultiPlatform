package org.abolestan.pulse

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.abolestan.pulse.capture.CallSiteFilter
import org.abolestan.pulse.capture.LogRecord
import org.abolestan.pulse.capture.NetworkRecorder
import org.abolestan.pulse.capture.installCrashCapture
import org.abolestan.pulse.display.DefaultInspectorDelegate
import org.abolestan.pulse.display.InspectorDelegate
import org.abolestan.pulse.model.LogLevel
import org.abolestan.pulse.model.SessionRecord
import org.abolestan.pulse.model.stream.StreamProtocol
import org.abolestan.pulse.model.TaskType
import org.abolestan.pulse.platform.InspectorPlatform
import org.abolestan.pulse.platform.createInspectorPlatform
import org.abolestan.pulse.platform.isPlatformReady
import org.abolestan.pulse.recording.MqttRecording
import org.abolestan.pulse.recording.SocketIoRecording
import org.abolestan.pulse.recording.StreamRecording
import org.abolestan.pulse.redaction.RedactionRules
import org.abolestan.pulse.redaction.Redactor
import org.abolestan.pulse.remote.RemoteLogger
import org.abolestan.pulse.remote.RemoteSettingsStorage
import org.abolestan.pulse.store.InspectorStore
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

object Pulse {
    const val IS_AVAILABLE: Boolean = true
    private const val SOCKET_IO_METHOD = "GET"
    private const val MQTT_METHOD = "CONNECT"
    private const val CRASH_LABEL = "Crash"
    private val CRASH_FLUSH_TIMEOUT = 2.seconds

    val platform: InspectorPlatform by lazy { createInspectorPlatform() }

    private val session: SessionRecord by lazy {
        platform.session(Uuid.random().toString(), Clock.System.now().toEpochMilliseconds())
    }

    val store: InspectorStore by lazy {
        InspectorStore(
            fileSystem = platform.fileSystem,
            rootDirectory = platform.rootDirectory,
            sessionLock = platform.sessionLock,
            session = session,
            dispatcher = Dispatchers.IO.limitedParallelism(1),
        )
    }

    private val redactor = Redactor()

    val recorder: NetworkRecorder by lazy {
        NetworkRecorder(
            store = store,
            redactor = redactor,
        )
    }

    val remoteLogger: RemoteLogger by lazy {
        RemoteLogger(
            store = store,
            session = session,
            transport = platform.remoteTransport,
            storage = RemoteSettingsStorage(platform.fileSystem, platform.rootDirectory),
        )
    }

    var delegate: InspectorDelegate = DefaultInspectorDelegate

    var ignoredCallSitePackages: Set<String>
        get() = CallSiteFilter.ignoredPackages
        set(value) {
            CallSiteFilter.ignoredPackages = value
        }

    var redactionRules: RedactionRules
        get() = redactor.rules
        set(value) {
            redactor.rules = value
        }

    private val _isOpen = MutableStateFlow(false)
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    private var openCount = 0
    @Volatile
    var isStarted: Boolean = false
        private set

    internal fun opened() {
        openCount++
        _isOpen.value = true
    }

    internal fun closed() {
        openCount--
        _isOpen.value = openCount > 0
    }

    fun start() {
        if (isStarted || !isPlatformReady()) return
        isStarted = true
        store
        installCrashCapture(::crashed)
        store.execute {
            platform.fileSystem.deleteRecursively(platform.workDirectory)
            platform.removeLeftovers()
        }
        remoteLogger.start()
    }

    fun log(
        level: LogLevel,
        label: String,
        message: String,
        metadata: Map<String, String> = emptyMap(),
        throwable: Throwable? = null,
        callSite: Throwable? = null,
    ) {
        if (!isPlatformReady()) return
        recorder.log(
            LogRecord(
                level = level,
                label = label,
                text = message,
                metadata = metadata,
                throwable = throwable,
                callSite = callSite ?: Throwable(),
            ),
        )
    }

    fun reportDecodingFailure(
        method: String,
        url: String,
        cause: Throwable,
    ) {
        if (!isStarted) return
        recorder.decodingFailed(
            method = method,
            url = url,
            cause = cause,
        )
    }

    fun recordSocketIo(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): SocketIoRecording = SocketIoRecording(
        if (isStarted) {
            StreamRecording(
                recorder = recorder,
                url = url,
                method = SOCKET_IO_METHOD,
                headers = headers,
                protocol = StreamProtocol.SOCKET_IO,
                taskType = TaskType.WEB_SOCKET,
            )
        } else {
            null
        },
    )

    fun recordMqtt(url: String): MqttRecording = MqttRecording(
        if (isStarted) {
            StreamRecording(
                recorder = recorder,
                url = url,
                method = MQTT_METHOD,
                headers = emptyMap(),
                protocol = StreamProtocol.MQTT,
                taskType = TaskType.STREAM,
            )
        } else {
            null
        },
    )

    private fun crashed(throwable: Throwable) {
        recorder.log(
            LogRecord(
                level = LogLevel.CRITICAL,
                label = CRASH_LABEL,
                text = throwable.toString(),
                throwable = throwable,
            ),
        )
        runBlocking { withTimeoutOrNull(CRASH_FLUSH_TIMEOUT) { store.awaitIdle() } }
    }
}
