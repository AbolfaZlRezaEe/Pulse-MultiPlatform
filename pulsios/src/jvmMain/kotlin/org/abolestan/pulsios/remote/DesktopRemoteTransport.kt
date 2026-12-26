package org.abolestan.pulsios.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketException
import java.net.SocketTimeoutException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

internal class DesktopRemoteTransport(
    private val serviceType: String = SERVICE_TYPE,
    private val destination: InetSocketAddress = InetSocketAddress(MDNS_GROUP, MDNS_PORT),
) : RemoteTransport {
    private companion object {
        const val SERVICE_TYPE = "_pulse._tcp.local."
        const val MDNS_GROUP = "224.0.0.251"
        const val MDNS_PORT = 5353
        const val PACKET_SIZE = 9_000
        const val RECEIVE_TIMEOUT = 250
        val QUERY_INTERVAL = 3.seconds
        val LIFETIME = 10.seconds
    }

    override fun browse(): Flow<List<RemoteServer>> = channelFlow {
        val results = addresses().map { runCatching { socket(it) } }
        val sockets = results.mapNotNull { it.getOrNull() }
        if (sockets.isEmpty()) results.firstOrNull()?.onFailure { throw it }
        val servers = linkedMapOf<String, Pair<RemoteServer, TimeSource.Monotonic.ValueTimeMark>>()
        trySend(emptyList())
        var published = emptyList<RemoteServer>()
        fun publish(found: List<RemoteServer>) = synchronized(servers) {
            found.forEach { servers[it.name] = it to TimeSource.Monotonic.markNow() }
            servers.values.removeAll { it.second.elapsedNow() > LIFETIME }
            val current = servers.values.map { it.first }
            if (current != published) {
                published = current
                trySend(current)
            }
        }
        sockets.forEach { socket ->
            launch {
                val query = MdnsMessage.query(serviceType)
                val packet = DatagramPacket(ByteArray(PACKET_SIZE), PACKET_SIZE)
                var queriedAt: TimeSource.Monotonic.ValueTimeMark? = null
                while (true) {
                    ensureActive()
                    if (queriedAt == null || queriedAt.elapsedNow() >= QUERY_INTERVAL) {
                        queriedAt = TimeSource.Monotonic.markNow()
                        runCatching { socket.send(DatagramPacket(query, query.size, destination)) }
                        publish(emptyList())
                    }
                    packet.length = PACKET_SIZE
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    } catch (error: SocketException) {
                        ensureActive()
                        throw error
                    }
                    publish(
                        MdnsMessage.servers(
                            data = packet.data,
                            length = packet.length,
                            serviceType = serviceType,
                            source = packet.address,
                        ),
                    )
                }
            }
        }
        awaitClose { sockets.forEach { it.close() } }
    }.flowOn(Dispatchers.IO)

    override suspend fun connect(
        server: RemoteServer,
        key: ByteArray?,
    ): RemoteChannel = SocketRemoteChannel.connect(server, key)

    private fun socket(address: InetAddress): MulticastSocket {
        val socket = MulticastSocket(InetSocketAddress(address, 0))
        socket.soTimeout = RECEIVE_TIMEOUT
        runCatching { socket.networkInterface = NetworkInterface.getByInetAddress(address) }
        return socket
    }

    private fun addresses(): List<InetAddress> = NetworkInterface.getNetworkInterfaces().asSequence()
        .filter { it.isUp && !it.isPointToPoint && it.supportsMulticast() }
        .flatMap { it.inetAddresses.asSequence().filterIsInstance<Inet4Address>().take(1) }
        .toList()
}
