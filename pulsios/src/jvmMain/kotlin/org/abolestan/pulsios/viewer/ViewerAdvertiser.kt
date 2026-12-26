package org.abolestan.pulsios.viewer

import org.abolestan.pulsios.link.ViewerProtocol
import java.net.Inet4Address
import java.net.NetworkInterface
import javax.jmdns.JmDNS
import javax.jmdns.ServiceInfo

internal class ViewerAdvertiser {
    private var instances = emptyList<JmDNS>()

    fun addresses(): List<Inet4Address> = runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { it.isUp && !it.isPointToPoint && !it.isLoopback && it.supportsMulticast() }
            .flatMap { it.inetAddresses.asSequence().filterIsInstance<Inet4Address>().take(1) }
            .toList()
    }.getOrDefault(emptyList())

    @Synchronized
    fun advertise(
        name: String,
        port: Int,
    ) {
        stop()
        instances = addresses().mapNotNull { address ->
            runCatching {
                JmDNS.create(address).also {
                    it.registerService(
                        ServiceInfo.create("${ViewerProtocol.SERVICE_TYPE}.local.", name.replace('.', ' '), port, ""),
                    )
                }
            }.getOrNull()
        }
    }

    @Synchronized
    fun stop() {
        instances.forEach { runCatching(it::close) }
        instances = emptyList()
    }
}
