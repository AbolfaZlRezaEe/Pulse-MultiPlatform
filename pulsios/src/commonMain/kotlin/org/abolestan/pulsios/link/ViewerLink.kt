package org.abolestan.pulsios.link

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.remote.RemoteAccessException
import org.abolestan.pulsios.remote.RemoteChannel
import org.abolestan.pulsios.remote.RemoteServer
import org.abolestan.pulsios.store.InspectorStore
import kotlin.io.encoding.Base64
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

internal class ViewerLink(
    private val store: InspectorStore,
    private val session: SessionRecord,
    private val environment: LinkEnvironment,
    private val ownViewerId: () -> String? = { null },
    dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1),
) {
    private companion object {
        val SCAN_INTERVAL = 4.seconds
        val PROBE_TIMEOUT = 3.seconds
        val FOUND_LIFETIME = 20.seconds
        val RETRY_INTERVAL = 3.seconds
        val REFUSED_RETRY_INTERVAL = 30.seconds
        const val ADDRESS_LIMIT = 8
    }

    private val scope = CoroutineScope(SupervisorJob() + dispatcher + CoroutineExceptionHandler { _, _ -> })
    private val storage = LinkStorage(environment.vault)
    private val _state = MutableStateFlow(ViewerLinkState())
    val state: StateFlow<ViewerLinkState> = _state.asStateFlow()

    private var settings = LinkSettings()
    private var discovered = emptyList<RemoteServer>()
    private val found = LinkedHashMap<String, FoundViewer>()
    private val links = HashMap<String, Job>()
    private val channels = HashMap<String, SecureChannel>()
    private val statuses = HashMap<String, ViewerStatus>()
    private var browserJob: Job? = null
    private var scanJob: Job? = null
    private var pairingJob: Job? = null
    private var accepted: CompletableDeferred<Boolean>? = null
    private var isStarted = false

    fun start() {
        scope.launch {
            if (isStarted) return@launch
            isStarted = true
            settings = storage.load()
            if (settings.isEnabled) enable() else publish()
        }
    }

    fun close() = scope.cancel()

    fun setEnabled(isEnabled: Boolean) {
        scope.launch {
            save(settings.copy(isEnabled = isEnabled))
            if (isEnabled) enable() else disable()
        }
    }

    fun restartDiscovery() {
        scope.launch {
            if (!settings.isEnabled) return@launch
            browserJob?.cancel()
            browse()
        }
    }

    fun addAddress(address: String) {
        scope.launch {
            _state.update { it.copy(isAddressFailed = false) }
            val server = server(address.trim())
            if (server == null || !probe(server)) {
                _state.update { it.copy(isAddressFailed = true) }
                return@launch
            }
            val normalized = "${server.host}:${server.port}"
            save(settings.copy(addresses = (settings.addresses - normalized + normalized).takeLast(ADDRESS_LIMIT)))
            publish()
        }
    }

    fun dismiss(viewerId: String) = _state.update { it.copy(dismissedViewerIds = it.dismissedViewerIds + viewerId) }

    fun pair(viewerId: String) {
        scope.launch {
            val viewer = found[viewerId] ?: return@launch
            pairingJob?.cancel()
            links.remove(viewerId)?.cancel()
            pairingJob = scope.launch { pair(viewer) }
        }
    }

    fun answerPairing(isAccepted: Boolean) {
        scope.launch {
            if (isAccepted && _state.value.pairing?.isFailed == false) {
                _state.update { it.copy(pairing = it.pairing?.copy(isAccepted = true)) }
                accepted?.complete(true)
            } else {
                pairingJob?.cancel()
                _state.update { it.copy(pairing = null) }
            }
        }
    }

    fun unpair(viewerId: String) {
        scope.launch {
            val channel = channels[viewerId]
            if (channel != null) runCatching { channel.send(ViewerMessage.Unpair) }
            forget(viewerId)
        }
    }

    private fun enable() {
        browse()
        scanJob = scope.launch {
            while (true) {
                scan()
                delay(SCAN_INTERVAL)
            }
        }
        publish()
    }

    private fun disable() {
        browserJob?.cancel()
        scanJob?.cancel()
        pairingJob?.cancel()
        links.values.forEach(Job::cancel)
        links.clear()
        found.clear()
        statuses.clear()
        _state.update { it.copy(pairing = null) }
        publish()
    }

    private fun browse() {
        browserJob = scope.launch {
            while (true) {
                try {
                    environment.transport.browse().collect { servers ->
                        discovered = servers
                        _state.update { it.copy(isAccessDenied = false) }
                        servers.forEach { launch { probe(it) } }
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    _state.update { it.copy(isAccessDenied = error is RemoteAccessException) }
                }
                discovered = emptyList()
                delay(SCAN_INTERVAL)
            }
        }
    }

    private suspend fun scan() {
        val saved = settings.viewers
            .filter { it.host.isNotEmpty() }
            .mapNotNull { server("${it.host}:${it.port}") }
        val manual = (settings.addresses + environment.addresses).mapNotNull(::server)
        coroutineScope {
            (discovered + saved + manual)
                .distinct()
                .filterNot { server -> found.values.any { it.server == server && channels[it.id] != null } }
                .forEach { launch { probe(it) } }
        }
        found.values.removeAll { it.seenAt.elapsedNow() > FOUND_LIFETIME && channels[it.id] == null }
        publish()
        connectPaired()
    }

    private suspend fun probe(server: RemoteServer): Boolean {
        val greeting = runCatching {
            var channel: RemoteChannel? = null
            try {
                withTimeout(PROBE_TIMEOUT) {
                    val opened = environment.transport.connect(server, null)
                    channel = opened
                    DeviceHandshake(LinkFrames(opened)).greeting()
                }
            } finally {
                channel?.close()
            }
        }.getOrNull() ?: return false
        if (greeting.viewerId == ownViewerId()) return false
        val current = found[greeting.viewerId]
        val isPreferred = current == null || current.server.host.isLoopback() || !server.host.isLoopback()
        found[greeting.viewerId] = FoundViewer(
            id = greeting.viewerId,
            name = greeting.viewerName,
            server = if (isPreferred) server else current.server,
            seenAt = TimeSource.Monotonic.markNow(),
        )
        publish()
        connectPaired()
        return true
    }

    private fun String.isLoopback(): Boolean = this == "127.0.0.1" || this == "localhost"

    private fun connectPaired() {
        if (!settings.isEnabled) return
        settings.viewers.forEach { paired ->
            if (paired.id !in found || links[paired.id]?.isActive == true) return@forEach
            links[paired.id] = scope.launch { keepConnected(paired.id) }
        }
    }

    private suspend fun keepConnected(viewerId: String) {
        while (true) {
            val paired = settings.viewers.firstOrNull { it.id == viewerId } ?: return
            val viewer = found[viewerId] ?: return
            var retryInterval = RETRY_INTERVAL
            try {
                connect(viewer, paired)
            } catch (cancellation: CancellationException) {
                if (cancellation !is TimeoutCancellationException) throw cancellation
                status(viewerId, ViewerStatus.OFFLINE)
            } catch (error: Exception) {
                val isRefused = error is LinkException && error.isRefused
                if (isRefused) retryInterval = REFUSED_RETRY_INTERVAL
                status(viewerId, if (isRefused) ViewerStatus.REFUSED else ViewerStatus.OFFLINE)
            }
            delay(retryInterval)
        }
    }

    private suspend fun connect(
        viewer: FoundViewer,
        paired: PairedViewer,
    ) {
        status(viewer.id, ViewerStatus.CONNECTING)
        var channel: RemoteChannel? = null
        try {
            val link = withTimeout(ViewerProtocol.HANDSHAKE_TIMEOUT_MILLIS) {
                val opened = environment.transport.connect(viewer.server, null)
                channel = opened
                val handshake = DeviceHandshake(LinkFrames(opened))
                if (handshake.greeting().viewerId != paired.id) throw LinkException("Another viewer")
                handshake.resume(settings.deviceId, Base64.decode(paired.key)).also { introduce(it.channel) }
            }
            stream(viewer, link)
        } finally {
            channels.remove(viewer.id)
            channel?.close()
        }
    }

    private suspend fun introduce(channel: SecureChannel) = channel.send(
        ViewerMessage.Introduce(
            deviceId = settings.deviceId,
            platform = environment.platformName,
            session = session,
        ),
    )

    private suspend fun stream(
        viewer: FoundViewer,
        link: LinkSession,
    ) = coroutineScope {
        val channel = link.channel
        var heardAt = TimeSource.Monotonic.markNow()
        var replication: Job? = null
        remember(viewer)
        channels[viewer.id] = channel
        status(viewer.id, ViewerStatus.CONNECTED)
        val heartbeat = launch {
            while (true) {
                channel.send(ViewerMessage.Ping)
                delay(ViewerProtocol.PING_INTERVAL_MILLIS)
                if (heardAt.elapsedNow().inWholeMilliseconds > ViewerProtocol.SILENCE_TIMEOUT_MILLIS) channel.close()
            }
        }
        try {
            while (true) {
                val message = channel.receive()
                heardAt = TimeSource.Monotonic.markNow()
                found[viewer.id]?.let { found[viewer.id] = it.copy(seenAt = heardAt) }
                when (message) {
                    is ViewerMessage.Have -> {
                        replication?.cancel()
                        replication = launch { LinkReplicator(store, channel, message).run() }
                    }
                    ViewerMessage.Unpair -> {
                        forget(viewer.id)
                        break
                    }
                    else -> Unit
                }
            }
        } finally {
            heartbeat.cancel()
            replication?.cancel()
        }
    }

    private suspend fun pair(viewer: FoundViewer) {
        _state.update { it.copy(pairing = PairingPrompt(viewer.name)) }
        val answer = CompletableDeferred<Boolean>()
        accepted = answer
        var channel: RemoteChannel? = null
        try {
            withTimeout(ViewerProtocol.PAIRING_TIMEOUT_MILLIS) {
                val opened = environment.transport.connect(viewer.server, null)
                channel = opened
                val handshake = DeviceHandshake(LinkFrames(opened))
                if (handshake.greeting().viewerId != viewer.id) throw LinkException("Another viewer")
                val link = handshake.pair()
                introduce(link.channel)
                _state.update { it.copy(pairing = PairingPrompt(viewer.name, link.code)) }
                coroutineScope {
                    val confirmation = launch {
                        val message = link.channel.receive(ViewerProtocol.PAIRING_FRAME_LIMIT)
                        if (message != ViewerMessage.Confirm) throw LinkException("Pairing rejected")
                    }
                    answer.await()
                    link.channel.send(ViewerMessage.Confirm)
                    confirmation.join()
                }
                save(
                    settings.copy(
                        viewers = settings.viewers.filterNot { it.id == viewer.id } + PairedViewer(
                            id = viewer.id,
                            name = viewer.name,
                            key = Base64.encode(link.pairingKey),
                            host = viewer.server.host,
                            port = viewer.server.port,
                        ),
                    ),
                )
            }
            statuses.remove(viewer.id)
            _state.update { it.copy(pairing = null) }
            publish()
            channel?.close()
            connectPaired()
        } catch (cancellation: CancellationException) {
            if (cancellation !is TimeoutCancellationException) throw cancellation
            _state.update { it.copy(pairing = it.pairing?.copy(isFailed = true)) }
        } catch (error: Exception) {
            _state.update { it.copy(pairing = it.pairing?.copy(isFailed = true)) }
        } finally {
            channel?.close()
        }
    }

    private fun remember(viewer: FoundViewer) {
        val updated = settings.viewers.map {
            if (it.id != viewer.id || viewer.server.host.isEmpty()) {
                it
            } else {
                it.copy(name = viewer.name, host = viewer.server.host, port = viewer.server.port)
            }
        }
        if (updated != settings.viewers) save(settings.copy(viewers = updated))
    }

    private fun forget(viewerId: String) {
        val job = links.remove(viewerId)
        statuses.remove(viewerId)
        save(settings.copy(viewers = settings.viewers.filterNot { it.id == viewerId }))
        dismiss(viewerId)
        publish()
        job?.cancel()
    }

    private fun server(address: String): RemoteServer? {
        if (address.isEmpty()) return null
        val hasPort = address.substringAfterLast(':', "").toIntOrNull() != null
        val host = if (hasPort) address.substringBeforeLast(':') else address
        val port = if (hasPort) address.substringAfterLast(':').toInt() else ViewerProtocol.DEFAULT_PORT
        if (host.isEmpty() || host.any { it.isWhitespace() || it == '/' } || port !in 1..65_535) return null
        return RemoteServer(name = "$host:$port", host = host, port = port)
    }

    private fun status(
        viewerId: String,
        status: ViewerStatus,
    ) {
        statuses[viewerId] = status
        publish()
    }

    private fun save(updated: LinkSettings) {
        settings = updated
        storage.save(updated)
    }

    private fun publish() {
        val paired = settings.viewers.map { viewer ->
            val current = found[viewer.id]
            ViewerEntry(
                id = viewer.id,
                name = current?.name ?: viewer.name,
                host = current?.server?.host ?: viewer.host,
                port = current?.server?.port ?: viewer.port,
                isPaired = true,
                status = statuses[viewer.id] ?: ViewerStatus.OFFLINE,
            )
        }
        val available = found.values
            .filter { viewer -> settings.viewers.none { it.id == viewer.id } }
            .map {
                ViewerEntry(
                    id = it.id,
                    name = it.name,
                    host = it.server.host,
                    port = it.server.port,
                    isPaired = false,
                    status = ViewerStatus.AVAILABLE,
                )
            }
        _state.update { it.copy(isEnabled = settings.isEnabled, viewers = paired + available) }
    }
}
