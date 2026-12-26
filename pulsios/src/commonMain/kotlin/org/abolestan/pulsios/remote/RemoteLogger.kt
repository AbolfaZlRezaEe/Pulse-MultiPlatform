package org.abolestan.pulsios.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.store.InspectorEvent
import org.abolestan.pulsios.store.InspectorStore
import kotlin.time.Duration.Companion.seconds

/** Sends records to Pulse Pro on the local network. Use `Pulsios.remoteLogger`. */
class RemoteLogger(
    private val store: InspectorStore,
    private val session: SessionRecord,
    private val transport: RemoteTransport,
    private val storage: RemoteSettingsStorage,
    dispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
) {
    private companion object {
        val RETRY_INTERVAL = 5.seconds
        val CONNECTION_TIMEOUT = 5.seconds
        val BUFFER_DURATION = 3.seconds
        const val BUFFER_LIMIT = 1_000
    }

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val _state = MutableStateFlow(RemoteState())
    /** Enabled state, found servers and connection. */
    val state: StateFlow<RemoteState> = _state.asStateFlow()

    private var settings = RemoteSettings()
    private var isStarted = false
    private var buffer: ArrayDeque<InspectorEvent>? = ArrayDeque()
    private var browserJob: Job? = null
    private var eventsJob: Job? = null
    private var connectionJob: Job? = null
    private var timeoutJob: Job? = null
    private var connection: RemoteConnection? = null

    /** Loads the saved settings and reconnects if remote logging was on. `Pulsios` calls it. */
    fun start() = launch {
        if (isStarted) return@launch
        isStarted = true
        settings = storage.load()
        if (settings.isEnabled) enable()
        delay(BUFFER_DURATION)
        buffer = null
    }

    /** Turns remote logging on or off. The choice is saved. */
    fun setEnabled(isEnabled: Boolean) = launch {
        if (settings.isEnabled == isEnabled) return@launch
        save(settings.copy(isEnabled = isEnabled))
        if (isEnabled) enable() else disable()
    }

    /**
     * Connects to a server found on the network.
     *
     * @param server a server from `state.value.servers`.
     * @param passcode the passcode of a protected server.
     */
    fun connect(
        server: RemoteServer,
        passcode: String? = null,
    ) = launch {
        if (state.value.selectedServer == server.name) return@launch
        disconnect()
        select(server, passcode?.let(RemoteKey::derive))
        timeoutJob = launch {
            delay(CONNECTION_TIMEOUT)
            if (state.value.connection == RemoteConnectionState.CONNECTED) return@launch
            disconnect()
            _state.update { it.copy(failure = RemoteFailure(isProtected = passcode != null)) }
        }
    }

    /** Removes a saved server and its passcode, and disconnects. */
    fun forget(name: String) = launch {
        save(settings.copy(knownServers = settings.knownServers - name, keys = settings.keys - name))
        disconnect()
    }

    /** Clears the failure in [state]. */
    fun failureShown() = _state.update { it.copy(failure = null) }

    /** Opens a request in Pulse Pro, if connected. */
    fun open(task: NetworkTaskRecord) = launch { connection?.open(task) }

    /** Opens a log message in Pulse Pro, if connected. */
    fun open(message: LogMessageRecord) = launch { connection?.open(message) }

    private fun launch(block: suspend CoroutineScope.() -> Unit): Job = scope.launch(block = block)

    private fun enable() {
        _state.update { it.copy(isEnabled = true) }
        eventsJob = launch { store.events.collect(::received) }
        browserJob = launch {
            while (true) {
                try {
                    transport.browse().collect(::serversFound)
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    _state.update {
                        it.copy(
                            servers = emptyList(),
                            browserError = RemoteBrowserError(
                                message = error.message.orEmpty(),
                                isAccessDenied = error is RemoteAccessException,
                            ),
                        )
                    }
                }
                delay(RETRY_INTERVAL)
            }
        }
    }

    private fun disable() {
        browserJob?.cancel()
        eventsJob?.cancel()
        disconnect()
        _state.value = RemoteState()
    }

    private suspend fun received(event: InspectorEvent) {
        val current = connection
        if (current == null || current.isPaused) {
            buffer?.takeIf { it.size < BUFFER_LIMIT }?.addLast(event)
        } else {
            current.send(event)
        }
    }

    private fun serversFound(servers: List<RemoteServer>) {
        _state.update {
            it.copy(
                servers = servers.sortedBy { server -> server.name.lowercase() },
                browserError = null,
            )
        }
        if (state.value.selectedServer != null) return
        val known = settings.knownServers.firstNotNullOfOrNull { name ->
            servers.firstOrNull { it.name == name && (it.isProtected || settings.keys[name] == null) }
        }
        known?.let { select(it, settings.keys[it.name]) }
    }

    private fun select(
        server: RemoteServer,
        key: String?,
    ) {
        _state.update { it.copy(selectedServer = server.name, connection = RemoteConnectionState.CONNECTING) }
        connectionJob = launch {
            while (true) {
                val current = state.value.servers.firstOrNull { it.name == server.name }
                if (current != null) runCatching { run(current, key) }.onFailure { if (it is CancellationException) throw it }
                _state.update {
                    it.copy(connection = RemoteConnectionState.DISCONNECTED, isOpenOnMacSupported = false)
                }
                delay(RETRY_INTERVAL)
                _state.update { it.copy(connection = RemoteConnectionState.CONNECTING) }
            }
        }
    }

    private suspend fun run(
        server: RemoteServer,
        key: String?,
    ) {
        if (key != null && !server.isProtected) error("Refusing to send a passcode key to an unprotected server")
        val channel = transport.connect(server, key?.let(RemoteKey::bytes))
        val current = RemoteConnection(channel, store::readBody, store::storedStreamEvents)
        try {
            connection = current
            current.run(
                deviceId = settings.deviceId,
                session = session,
                onConnected = { connected(server.name, key, it) },
                onResumed = ::resumed,
            )
        } finally {
            if (connection === current) connection = null
            channel.close()
        }
    }

    private fun connected(
        name: String,
        key: String?,
        isOpenOnMacSupported: Boolean,
    ) {
        timeoutJob?.cancel()
        _state.update {
            it.copy(
                connection = RemoteConnectionState.CONNECTED,
                isOpenOnMacSupported = isOpenOnMacSupported,
            )
        }
        save(
            settings.copy(
                knownServers = settings.knownServers - name + name,
                keys = if (key == null) settings.keys else settings.keys + (name to key),
            ),
        )
    }

    private suspend fun resumed(current: RemoteConnection) {
        val events = buffer ?: return
        while (events.isNotEmpty()) current.send(events.removeFirst())
    }

    private fun disconnect() {
        timeoutJob?.cancel()
        connectionJob?.cancel()
        connection = null
        _state.update {
            it.copy(
                selectedServer = null,
                connection = RemoteConnectionState.DISCONNECTED,
                isOpenOnMacSupported = false,
            )
        }
    }

    private fun save(updated: RemoteSettings) {
        settings = updated
        storage.save(updated)
    }
}
