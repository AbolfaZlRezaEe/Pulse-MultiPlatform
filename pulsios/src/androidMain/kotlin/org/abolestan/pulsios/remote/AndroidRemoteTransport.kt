package org.abolestan.pulsios.remote

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import okio.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.Executor
import kotlin.coroutines.resume

internal class AndroidRemoteTransport(
    private val context: Context,
    private val serviceType: String = SERVICE_TYPE,
) : RemoteTransport {
    companion object {
        private const val SERVICE_TYPE = "_pulse._tcp"
        private const val PROTECTED_KEY = "protected"
        private const val DISCOVERY_CLOSED = "Discovery failed"
    }

    private val manager = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    override fun browse(): Flow<List<RemoteServer>> = flow {
        if (!LocalNetworkAccess.isGranted(context)) throw RemoteAccessException()
        discover().collect(::emit)
    }

    override suspend fun connect(
        server: RemoteServer,
        key: ByteArray?,
    ): RemoteChannel = SocketRemoteChannel.connect(server, key)

    private fun discover(): Flow<List<RemoteServer>> = callbackFlow {
        val servers = linkedMapOf<String, RemoteServer>()
        val found = Channel<NsdServiceInfo>(Channel.UNLIMITED)

        fun update(change: () -> Unit) = synchronized(servers) {
            change()
            trySend(servers.values.toList())
            Unit
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = update {}

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onServiceFound(info: NsdServiceInfo) {
                found.trySend(info)
            }

            override fun onServiceLost(info: NsdServiceInfo) = update { servers -= info.serviceName }

            override fun onStartDiscoveryFailed(
                serviceType: String,
                errorCode: Int,
            ) {
                close(IOException("$DISCOVERY_CLOSED ($errorCode)"))
            }

            override fun onStopDiscoveryFailed(
                serviceType: String,
                errorCode: Int,
            ) = Unit
        }
        launch {
            for (info in found) {
                val resolved = resolve(info) ?: continue
                val address = address(resolved) ?: continue
                update {
                    servers[info.serviceName] = RemoteServer(
                        name = info.serviceName,
                        isProtected = resolved.attributes[PROTECTED_KEY]?.decodeToString().toBoolean(),
                        host = address.hostAddress.orEmpty(),
                        port = resolved.port,
                    )
                }
            }
        }
        manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose { runCatching { manager.stopServiceDiscovery(listener) } }
    }

    private fun address(info: NsdServiceInfo): InetAddress? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return info.hostAddresses.firstOrNull { it is Inet4Address } ?: info.hostAddresses.firstOrNull()
        }
        @Suppress("DEPRECATION")
        return info.host
    }

    private suspend fun resolve(info: NsdServiceInfo): NsdServiceInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) resolveModern(info) else resolveLegacy(info)

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun resolveModern(info: NsdServiceInfo): NsdServiceInfo? =
        suspendCancellableCoroutine { continuation ->
            val callback = object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                    if (continuation.isActive) continuation.resume(null)
                }

                override fun onServiceUpdated(updated: NsdServiceInfo) {
                    if (!continuation.isActive || updated.hostAddresses.isEmpty()) return
                    runCatching { manager.unregisterServiceInfoCallback(this) }
                    continuation.resume(updated)
                }

                override fun onServiceLost() {
                    if (!continuation.isActive) return
                    runCatching { manager.unregisterServiceInfoCallback(this) }
                    continuation.resume(null)
                }

                override fun onServiceInfoCallbackUnregistered() = Unit
            }
            continuation.invokeOnCancellation { runCatching { manager.unregisterServiceInfoCallback(callback) } }
            manager.registerServiceInfoCallback(info, Executor(Runnable::run), callback)
        }

    @Suppress("DEPRECATION")
    private suspend fun resolveLegacy(info: NsdServiceInfo): NsdServiceInfo? =
        suspendCancellableCoroutine { continuation ->
            manager.resolveService(
                info,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(
                        failed: NsdServiceInfo,
                        errorCode: Int,
                    ) {
                        if (continuation.isActive) continuation.resume(null)
                    }

                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                        if (continuation.isActive) continuation.resume(resolved)
                    }
                },
            )
        }
}
