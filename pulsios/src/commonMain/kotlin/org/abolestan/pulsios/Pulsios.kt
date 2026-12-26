package org.abolestan.pulsios

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.abolestan.pulsios.capture.CallSiteFilter
import org.abolestan.pulsios.capture.LogRecord
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.installCrashCapture
import org.abolestan.pulsios.display.DefaultInspectorDelegate
import org.abolestan.pulsios.display.InspectorDelegate
import org.abolestan.pulsios.link.HostedViewer
import org.abolestan.pulsios.link.ViewerLink
import org.abolestan.pulsios.link.createLinkEnvironment
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.stream.StreamProtocol
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.platform.InspectorPlatform
import org.abolestan.pulsios.platform.createInspectorPlatform
import org.abolestan.pulsios.platform.isPlatformReady
import org.abolestan.pulsios.recording.MqttRecording
import org.abolestan.pulsios.recording.SocketIoRecording
import org.abolestan.pulsios.recording.StreamRecording
import org.abolestan.pulsios.redaction.RedactionRules
import org.abolestan.pulsios.redaction.Redactor
import org.abolestan.pulsios.remote.RemoteLogger
import org.abolestan.pulsios.remote.RemoteSettingsStorage
import org.abolestan.pulsios.store.InspectorStore
import kotlin.concurrent.Volatile
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

/**
 * The entry point of the Pulsios network inspector.
 *
 * There is nothing to set up. Pulsios starts itself, once and thread safely, the first time it is used: by attaching a
 * client (`addPulsios()`, `pulsiosInterceptor()`, `install(PulsiosKtor)`, `IosUrlSessionCapture.install`,
 * `IosNetworkCapture.start`), by calling [log], [reportDecodingFailure], [recordSocketIo] or [recordMqtt], or by opening
 * the inspector. On Android it also starts with the app, and only in the main process: other processes record nothing.
 *
 * Starting opens a new session, records uncaught exceptions, starts remote logging if it was enabled in the settings, and
 * looks for Pulsios Viewer on the local network (on iOS this can show the local network permission prompt). Nothing is
 * sent to a viewer before you pair with it.
 *
 * Recording functions can be called from any thread. Records are written on a background thread. Sensitive values are
 * redacted before they are stored, see [redactionRules].
 *
 * By default 256 MB and 14 days of sessions are kept, and a body over 8 MB is not stored. One app launch is one session.
 * Sessions can be exported and opened again as `.pulse` files from the inspector.
 *
 * ```kotlin
 * Pulsios.log(LogLevel.INFO, label = "Auth", message = "Signed in")
 * ```
 *
 * Ship `pulsios-noop` in release builds to record nothing.
 *
 * From Swift use `Pulsios.shared`. Kotlin default values are not available there, so pass every argument.
 */
object Pulsios {
    /** `true` in `pulsios` and `false` in `pulsios-noop`. */
    const val IS_AVAILABLE: Boolean = true
    private const val SOCKET_IO_METHOD = "GET"
    private const val MQTT_METHOD = "CONNECT"
    private const val CRASH_LABEL = "Crash"
    private val CRASH_FLUSH_TIMEOUT = 2.seconds

    /**
     * The platform services that Pulsios uses: storage location, sharing, clipboard and remote transport.
     * Reading it on Android before the app's `Context` is available throws. Not available in `pulsios-noop`.
     */
    val platform: InspectorPlatform by lazy { createInspectorPlatform() }

    private val session: SessionRecord by lazy {
        platform.session(Uuid.random().toString(), Clock.System.now().toEpochMilliseconds())
    }

    /**
     * The store that holds all recorded sessions. Read `store.snapshot` or collect `store.events` to observe what is recorded.
     * Reading this property does not start Pulsios, so check [isStarted] first. Not available in `pulsios-noop`.
     */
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

    /**
     * The low level recording API, used by the client integrations. Prefer [log] and the capture helpers.
     * Reading this property does not start Pulsios. Not available in `pulsios-noop`.
     */
    val recorder: NetworkRecorder by lazy {
        NetworkRecorder(
            store = store,
            redactor = redactor,
        )
    }

    /**
     * Sends records to Pulse Pro on the local network. It is off until it is enabled here or in the inspector settings.
     * Not available in `pulsios-noop`.
     */
    val remoteLogger: RemoteLogger by lazy {
        RemoteLogger(
            store = store,
            session = session,
            transport = platform.remoteTransport,
            storage = RemoteSettingsStorage(platform.fileSystem, platform.rootDirectory),
        )
    }

    internal val viewerLink: ViewerLink by lazy {
        ViewerLink(
            store = store,
            session = session,
            environment = createLinkEnvironment(platform),
            ownViewerId = { HostedViewer.id },
        )
    }

    /**
     * Customizes how the inspector shows records. Set it before the inspector is opened; an open inspector keeps the one it
     * started with. Not available in `pulsios-noop`.
     */
    var delegate: InspectorDelegate = DefaultInspectorDelegate

    /**
     * Code whose stack frames are skipped when Pulsios finds where a log message came from, for example your logging wrapper.
     * A frame is skipped when it contains one of these names (on iOS) or belongs to them (on the JVM and Android).
     * Your wrapper must also pass its own `Throwable()` as `callSite` to [log].
     *
     * ```kotlin
     * Pulsios.ignoredCallSitePackages = setOf("com.example.logger")
     * ```
     */
    var ignoredCallSitePackages: Set<String>
        get() = CallSiteFilter.ignoredPackages
        set(value) {
            CallSiteFilter.ignoredPackages = value
        }

    /**
     * Rules that hide sensitive values, in addition to the built-in ones. Rules apply to what is recorded after they are
     * set; records already stored are not changed. Exports contain only what was recorded.
     */
    var redactionRules: RedactionRules
        get() = redactor.rules
        set(value) {
            redactor.rules = value
        }

    private val _isOpen = MutableStateFlow(false)
    /**
     * `true` while the Android `PulsiosActivity` is open. It stays `false` for `PulsiosScreen` hosted by your own UI,
     * on desktop and on iOS.
     */
    val isOpen: StateFlow<Boolean> = _isOpen.asStateFlow()

    private var openCount = 0
    /** `true` after Pulsios has started and records. */
    @Volatile
    var isStarted: Boolean = false
        private set

    private val startup: Boolean by lazy {
        store
        installCrashCapture(::crashed)
        store.execute {
            platform.fileSystem.deleteRecursively(platform.workDirectory)
            platform.removeLeftovers()
        }
        remoteLogger.start()
        runCatching { viewerLink.start() }
        true
    }

    internal fun opened() {
        openCount++
        _isOpen.value = true
    }

    internal fun closed() {
        openCount--
        _isOpen.value = openCount > 0
    }

    /**
     * Starts Pulsios now. Optional: call it to record crashes and remote logging from app launch, before the first use.
     * Calling it again does nothing. On Android it does nothing until the app's `Context` is available, which is before
     * `Application.onCreate` in the main process and never in other processes.
     */
    fun start() {
        if (isStarted || !isPlatformReady()) return
        isStarted = startup
    }

    internal fun ensureStarted(): Boolean {
        start()
        return isStarted
    }

    /**
     * Records a log message. Starts Pulsios if needed, and does nothing if it cannot start.
     *
     * When [throwable] is given, its stack trace is stored as the text of the entry and [message] is not stored.
     * The text is cut at 200,000 characters and redacted.
     *
     * ```kotlin
     * Pulsios.log(
     *     level = LogLevel.DEBUG,
     *     label = "Cart",
     *     message = "Item added",
     *     metadata = mapOf("itemId" to "42"),
     * )
     * ```
     *
     * @param level severity of the message.
     * @param label a group name, such as a feature or module, that can be filtered in the inspector.
     * @param message the text of the entry.
     * @param metadata extra key and value pairs. Sensitive names and values are redacted.
     * @param throwable an error to attach. See above.
     * @param callSite a `Throwable()` created where the message comes from, used to show the file, function and line.
     * Only needed in a logging wrapper.
     */
    fun log(
        level: LogLevel,
        label: String,
        message: String,
        metadata: Map<String, String> = emptyMap(),
        throwable: Throwable? = null,
        callSite: Throwable? = null,
    ) {
        if (!ensureStarted()) return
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

    /**
     * Marks a recorded request as failed because your app could not decode its response. The newest request of the current
     * session with the same [method] and [url] gets the error; if there is none, nothing happens. If the request is still
     * running, the error is added when it finishes.
     *
     * ```kotlin
     * try {
     *     json.decodeFromString<User>(body)
     * } catch (error: SerializationException) {
     *     Pulsios.reportDecodingFailure(method = "GET", url = url, cause = error)
     * }
     * ```
     *
     * @param method the HTTP method of the request. Case is ignored.
     * @param url the full URL of the request, as the client sent it.
     * @param cause the decoding exception. Its message, and the messages of its causes, give the error path and kind.
     */
    fun reportDecodingFailure(
        method: String,
        url: String,
        cause: Throwable,
    ) {
        if (!ensureStarted()) return
        recorder.decodingFailed(
            method = method,
            url = url,
            cause = cause,
        )
    }

    /**
     * Creates a recording for a Socket.IO connection that no client integration captures. Report the traffic on the
     * returned object and call [SocketIoRecording.closed] or [SocketIoRecording.failed] at the end.
     * If Pulsios cannot start, the returned object does nothing.
     *
     * ```kotlin
     * val recording = Pulsios.recordSocketIo("https://example.com/socket.io/")
     * recording.connected()
     * recording.sent(event = "join", arguments = "[\"room\"]")
     * recording.closed()
     * ```
     *
     * @param url the server URL.
     * @param headers the headers of the connection request. Sensitive ones are redacted.
     */
    fun recordSocketIo(
        url: String,
        headers: Map<String, String> = emptyMap(),
    ): SocketIoRecording = SocketIoRecording(
        if (ensureStarted()) {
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

    /**
     * Creates a recording for one MQTT connection. Report the traffic on the returned object and call
     * [MqttRecording.disconnected] or [MqttRecording.failed] at the end. If Pulsios cannot start, the returned object does
     * nothing.
     *
     * ```kotlin
     * val recording = Pulsios.recordMqtt("mqtt://broker.example.com:1883")
     * recording.connecting(clientId = "phone-1")
     * recording.published(topic = "home/light", payload = "on".encodeToByteArray())
     * recording.disconnected()
     * ```
     *
     * @param url the broker URL.
     */
    fun recordMqtt(url: String): MqttRecording = MqttRecording(
        if (ensureStarted()) {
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
