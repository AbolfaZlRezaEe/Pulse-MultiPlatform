package org.abolestan.pulsios.viewer

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.abolestan.pulsios.link.HandshakeMessage
import org.abolestan.pulsios.link.LinkException
import org.abolestan.pulsios.link.LinkFrames
import org.abolestan.pulsios.link.LinkSession
import org.abolestan.pulsios.link.PairingVault
import org.abolestan.pulsios.link.SecureChannel
import org.abolestan.pulsios.link.ViewerHandshake
import org.abolestan.pulsios.link.ViewerMessage
import org.abolestan.pulsios.link.ViewerProtocol
import org.abolestan.pulsios.model.BodyRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.remote.SocketRemoteChannel
import org.abolestan.pulsios.store.InspectorStore
import java.io.File
import java.net.BindException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.encoding.Base64
import kotlin.uuid.Uuid

internal class ViewerServer(
    directory: File,
    private val name: String,
    private val vault: PairingVault,
    private val preferredPort: Int = ViewerProtocol.DEFAULT_PORT,
    private val isAdvertised: Boolean = true,
) {
    private companion object {
        const val DEVICES_DIRECTORY = "devices"
        const val CONNECTION_LIMIT = 32
        const val REQUEST_LIMIT = 3
        const val PAIR_ATTEMPTS = 6
        const val TOTAL_PAIR_ATTEMPTS = 20
        const val ANY_HOST = ""
        const val FAILED_ATTEMPTS = 20
        const val DEVICE_LIMIT = 64
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val mirrors = DeviceMirrors(File(directory, DEVICES_DIRECTORY))
    private val advertiser = ViewerAdvertiser()
    private val connections = AtomicInteger()
    private val pairAttempts = AttemptLimiter(PAIR_ATTEMPTS)
    private val totalPairAttempts = AttemptLimiter(TOTAL_PAIR_ATTEMPTS)
    private val failures = AttemptLimiter(FAILED_ATTEMPTS)
    private val online = HashMap<String, Job>()
    private val channels = HashMap<String, SecureChannel>()
    private val answers = HashMap<String, CompletableDeferred<Boolean>>()
    private val _state = MutableStateFlow(ViewerServerState(name = name))
    val state: StateFlow<ViewerServerState> = _state.asStateFlow()

    private var settings = load()
    private var serverSocket: ServerSocket? = null

    val viewerId: String
        get() = settings.viewerId

    init {
        publish()
    }

    @Synchronized
    fun start() {
        if (serverSocket != null) return
        val socket = runCatching { bind() }.getOrNull()
        if (socket == null) {
            _state.update { it.copy(isFailed = true) }
            return
        }
        serverSocket = socket
        _state.update {
            it.copy(
                port = socket.localPort,
                addresses = advertiser.addresses().mapNotNull { address -> address.hostAddress },
                isFailed = false,
            )
        }
        CoroutineScope(scope.coroutineContext + Dispatchers.IO).launch { accept(socket) }
        if (isAdvertised) scope.launch { withContext(Dispatchers.IO) { advertiser.advertise(name, socket.localPort) } }
    }

    fun close() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        scope.cancel()
        advertiser.stop()
        mirrors.close()
    }

    fun store(deviceId: String): InspectorStore? {
        val device = settings.devices.firstOrNull { it.id == deviceId } ?: return null
        return mirrors.open(deviceId, device.session)
    }

    fun answer(
        requestId: String,
        isAccepted: Boolean,
    ) {
        scope.launch {
            val answer = answers[requestId] ?: return@launch
            if (isAccepted) {
                _state.update { current ->
                    current.copy(
                        requests = current.requests.map {
                            if (it.id == requestId) it.copy(isAccepted = true) else it
                        },
                    )
                }
            }
            answer.complete(isAccepted)
        }
    }

    fun unpair(deviceId: String) {
        scope.launch {
            channels[deviceId]?.let { runCatching { it.send(ViewerMessage.Unpair) } }
            remove(deviceId)
        }
    }

    private fun bind(): ServerSocket {
        val preferred = ServerSocket()
        return try {
            preferred.apply { bind(InetSocketAddress(preferredPort)) }
        } catch (_: BindException) {
            preferred.close()
            ServerSocket(0)
        }
    }

    private fun CoroutineScope.accept(server: ServerSocket) {
        while (!server.isClosed) {
            val socket = runCatching { server.accept() }.getOrNull() ?: continue
            if (connections.incrementAndGet() > CONNECTION_LIMIT) {
                connections.decrementAndGet()
                runCatching { socket.close() }
                continue
            }
            scope.launch {
                try {
                    serve(socket)
                } finally {
                    connections.decrementAndGet()
                    runCatching { socket.close() }
                }
            }
        }
    }

    private suspend fun serve(socket: Socket) {
        val host = socket.inetAddress?.hostAddress.orEmpty()
        if (!failures.allows(host)) return
        var isRequested = false
        runCatching {
            socket.tcpNoDelay = true
            val handshake = ViewerHandshake(LinkFrames(SocketRemoteChannel.accepted(socket)))
            val request = withTimeout(ViewerProtocol.HANDSHAKE_TIMEOUT_MILLIS) {
                handshake.greet(settings.viewerId, name)
                handshake.request()
            }
            isRequested = true
            when (request) {
                is HandshakeMessage.Pair -> pair(host, handshake, request)
                is HandshakeMessage.Resume -> resume(host, handshake, request)
                else -> failures.record(host)
            }
        }.onFailure { error ->
            val isHostile = error is LinkException && error.isRefused
            if (isRequested && isHostile) failures.record(host)
        }
    }

    private suspend fun pair(
        host: String,
        handshake: ViewerHandshake,
        request: HandshakeMessage.Pair,
    ) {
        val isAllowed = pairAttempts.allows(host) && totalPairAttempts.allows(ANY_HOST)
        if (!isAllowed || answers.size >= REQUEST_LIMIT) {
            handshake.refuse()
            return
        }
        pairAttempts.record(host)
        totalPairAttempts.record(ANY_HOST)
        val requestId = Uuid.random().toString()
        val answer = CompletableDeferred<Boolean>()
        answers[requestId] = answer
        try {
            withTimeout(ViewerProtocol.PAIRING_TIMEOUT_MILLIS) {
                val (link, introduction) = withTimeout(ViewerProtocol.HANDSHAKE_TIMEOUT_MILLIS) {
                    val link = handshake.pair(request)
                    link to introduction(link)
                }
                val session = introduction.session
                _state.update {
                    it.copy(
                        requests = it.requests + PairRequest(
                            id = requestId,
                            deviceName = session.deviceName,
                            appName = session.appName,
                            platform = introduction.platform,
                            code = link.code,
                        ),
                    )
                }
                coroutineScope {
                    val confirmation = launch {
                        val message = link.channel.receive(ViewerProtocol.PAIRING_FRAME_LIMIT)
                        if (message != ViewerMessage.Confirm) throw LinkException("Pairing rejected")
                    }
                    if (!answer.await()) throw LinkException("Pairing rejected")
                    confirmation.join()
                }
                add(
                    PairedDevice(
                        id = introduction.deviceId,
                        key = Base64.encode(link.pairingKey),
                        platform = introduction.platform,
                        session = session,
                    ),
                )
                link.channel.send(ViewerMessage.Confirm)
            }
        } finally {
            answers.remove(requestId)
            _state.update { current -> current.copy(requests = current.requests.filterNot { it.id == requestId }) }
        }
    }

    private suspend fun resume(
        host: String,
        handshake: ViewerHandshake,
        request: HandshakeMessage.Resume,
    ) {
        val device = settings.devices.firstOrNull { it.id == request.deviceId }
        if (device == null) {
            handshake.refuse()
            return
        }
        val link = withTimeout(ViewerProtocol.HANDSHAKE_TIMEOUT_MILLIS) {
            handshake.resume(request, Base64.decode(device.key))
        }
        val introduction = withTimeout(ViewerProtocol.HANDSHAKE_TIMEOUT_MILLIS) { introduction(link) }
        if (introduction.deviceId != device.id) throw LinkException("Wrong device", true)
        receive(device.copy(platform = introduction.platform, session = introduction.session), link.channel)
    }

    private suspend fun introduction(link: LinkSession): ViewerMessage.Introduce {
        val message = link.channel.receive(ViewerProtocol.PAIRING_FRAME_LIMIT) as? ViewerMessage.Introduce
            ?: throw LinkException("No introduction")
        if (!ViewerProtocol.isIdentifier(message.deviceId) || !ViewerProtocol.isIdentifier(message.session.id)) {
            throw LinkException("Invalid identifier", true)
        }
        return message.copy(
            platform = ViewerProtocol.name(message.platform),
            session = sanitized(message.session),
        )
    }

    private fun sanitized(session: SessionRecord): SessionRecord = SessionRecord(
        id = session.id,
        createdAt = session.createdAt,
        appName = ViewerProtocol.name(session.appName),
        appVersion = ViewerProtocol.name(session.appVersion),
        deviceName = ViewerProtocol.name(session.deviceName),
        systemName = ViewerProtocol.name(session.systemName),
        appIdentifier = ViewerProtocol.name(session.appIdentifier),
    )

    private suspend fun receive(
        device: PairedDevice,
        channel: SecureChannel,
    ) = coroutineScope {
        online.put(device.id, coroutineContext.job)?.cancel()
        channels[device.id] = channel
        update(device)
        try {
            val store = mirrors.open(device.id, device.session)
            store.awaitIdle()
            channel.send(have(store))
            while (true) {
                val message = channel.receive(silenceMillis = ViewerProtocol.SILENCE_TIMEOUT_MILLIS)
                when (message) {
                    is ViewerMessage.Task -> mirror(store, message.task)
                    is ViewerMessage.Message -> {
                        if (ViewerProtocol.isIdentifier(message.message.id)) store.mirrorMessage(message.message)
                    }
                    is ViewerMessage.Body -> mirror(store, message)
                    is ViewerMessage.Events -> {
                        if (ViewerProtocol.isIdentifier(message.taskId)) {
                            store.mirrorStreamEvents(message.taskId, message.events)
                        }
                    }
                    ViewerMessage.Ping -> channel.send(ViewerMessage.Pong)
                    ViewerMessage.Unpair -> {
                        remove(device.id)
                        break
                    }
                    else -> Unit
                }
            }
        } finally {
            if (channels[device.id] === channel) {
                channels.remove(device.id)
                online.remove(device.id)
                publish()
            }
        }
    }

    private fun have(store: InspectorStore): ViewerMessage.Have {
        val snapshot = store.snapshot.value
        return ViewerMessage.Have(
            taskIds = snapshot.tasks
                .filter { it.sessionId == store.currentSessionId && it.state != TaskState.PENDING }
                .map { it.id },
            messageIds = snapshot.messages.filter { it.sessionId == store.currentSessionId }.map { it.id },
        )
    }

    private fun mirror(
        store: InspectorStore,
        task: NetworkTaskRecord,
    ) {
        if (!ViewerProtocol.isIdentifier(task.id)) return
        store.mirrorTask(
            task.copy(
                requestBody = task.requestBody?.takeIf(::isSafe),
                responseBody = task.responseBody?.takeIf(::isSafe),
            ),
        )
    }

    private fun isSafe(body: BodyRecord): Boolean = ViewerProtocol.isFileName(body.fileName)

    private fun mirror(
        store: InspectorStore,
        body: ViewerMessage.Body,
    ) {
        if (!ViewerProtocol.isFileName(body.fileName)) return
        val data = Base64.decode(body.data)
        if (data.size <= ViewerProtocol.BODY_LIMIT) store.mirrorBody(body.fileName, data)
    }

    private fun add(device: PairedDevice) {
        val others = settings.devices.filterNot { it.id == device.id }
        if (others.size >= DEVICE_LIMIT) throw LinkException("Too many devices")
        save(settings.copy(devices = others + device))
    }

    private fun update(device: PairedDevice) {
        save(settings.copy(devices = settings.devices.map { if (it.id == device.id) device else it }))
    }

    private suspend fun remove(deviceId: String) {
        val connection = online.remove(deviceId)
        channels.remove(deviceId)
        save(settings.copy(devices = settings.devices.filterNot { it.id == deviceId }))
        mirrors.remove(deviceId)
        connection?.cancel()
    }

    private fun load(): ViewerSettings {
        val saved = runCatching {
            vault.read()?.let { ViewerProtocol.json.decodeFromString(ViewerSettings.serializer(), it.decodeToString()) }
        }.getOrNull() ?: ViewerSettings()
        if (saved.viewerId.isNotEmpty()) return saved
        return saved.copy(viewerId = Uuid.random().toString()).also(::write)
    }

    private fun write(updated: ViewerSettings) {
        runCatching {
            vault.write(ViewerProtocol.json.encodeToString(ViewerSettings.serializer(), updated).encodeToByteArray())
        }
    }

    private fun save(updated: ViewerSettings) {
        settings = updated
        write(updated)
        publish()
    }

    private fun publish() {
        val devices = settings.devices.map {
            ViewerDevice(
                id = it.id,
                deviceName = it.session.deviceName,
                appName = it.session.appName,
                platform = it.platform,
                systemName = it.session.systemName,
                sessionId = it.session.id,
                isOnline = it.id in channels,
            )
        }
        _state.update { current -> current.copy(devices = devices.sortedBy { !it.isOnline }) }
    }
}
