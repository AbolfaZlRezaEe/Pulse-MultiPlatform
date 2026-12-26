package org.abolestan.pulsios.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceListener

internal class DesktopRemoteTransport(
    private val serviceType: String = SERVICE_TYPE,
) : RemoteTransport {
    private companion object {
        const val SERVICE_TYPE = "_pulse._tcp.local."
        const val PROTECTED_KEY = "protected"
    }

    override fun browse(): Flow<List<RemoteServer>> = callbackFlow {
        val servers = linkedMapOf<String, RemoteServer>()
        val listener = object : ServiceListener {
            override fun serviceAdded(event: ServiceEvent) = event.dns.requestServiceInfo(event.type, event.name)

            override fun serviceRemoved(event: ServiceEvent) = update { servers -= event.name }

            override fun serviceResolved(event: ServiceEvent) {
                val info = event.info
                val address = info.inet4Addresses.firstOrNull() ?: return
                update {
                    servers[event.name] = RemoteServer(
                        name = event.name,
                        isProtected = info.getPropertyString(PROTECTED_KEY).toBoolean(),
                        host = address.hostAddress,
                        port = info.port,
                    )
                }
            }

            private fun update(change: () -> Unit) = synchronized(servers) {
                change()
                trySend(servers.values.toList())
                Unit
            }
        }
        val results = addresses().map { runCatching { JmDNS.create(it) } }
        val browsers = results.mapNotNull { it.getOrNull() }
        if (browsers.isEmpty()) results.firstOrNull()?.onFailure { throw it }
        browsers.forEach { it.addServiceListener(serviceType, listener) }
        trySend(emptyList())
        awaitClose { browsers.forEach { runCatching(it::close) } }
    }.flowOn(Dispatchers.IO)

    override suspend fun connect(
        server: RemoteServer,
        key: ByteArray?,
    ): RemoteChannel = SocketRemoteChannel.connect(server, key)

    private fun addresses(): List<InetAddress> = NetworkInterface.getNetworkInterfaces().asSequence()
        .filter { it.isUp && !it.isPointToPoint && it.supportsMulticast() }
        .flatMap { it.inetAddresses.asSequence().filterIsInstance<Inet4Address>().take(1) }
        .toList()
}
