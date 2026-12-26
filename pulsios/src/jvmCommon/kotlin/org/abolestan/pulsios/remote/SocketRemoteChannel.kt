package org.abolestan.pulsios.remote

import org.abolestan.pulsios.remote.tls.PskTlsSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class SocketRemoteChannel private constructor(
    private val socket: Socket,
    private val input: InputStream,
    private val output: OutputStream,
) : RemoteChannel {
    companion object {
        private const val BUFFER_SIZE = 65_536
        private const val CONNECT_TIMEOUT = 5_000

        fun accepted(socket: Socket): RemoteChannel =
            SocketRemoteChannel(socket, socket.getInputStream(), socket.getOutputStream())

        suspend fun connect(
            server: RemoteServer,
            key: ByteArray?,
        ): RemoteChannel {
            val socket = Socket()
            return blocking(socket) {
                socket.tcpNoDelay = true
                socket.keepAlive = true
                socket.connect(InetSocketAddress(server.host, server.port), CONNECT_TIMEOUT)
                if (key == null) {
                    SocketRemoteChannel(socket, socket.getInputStream(), socket.getOutputStream())
                } else {
                    val session = PskTlsSession(
                        input = socket.getInputStream(),
                        sink = socket.getOutputStream(),
                        key = key,
                    )
                    session.handshake()
                    SocketRemoteChannel(socket, session.input, session.output)
                }
            }
        }

        private suspend fun <T> blocking(
            socket: Socket,
            block: () -> T,
        ): T = suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { runCatching(socket::close) }
            Dispatchers.IO.asExecutor().execute {
                runCatching(block).fold(
                    onSuccess = continuation::resume,
                    onFailure = { error ->
                        runCatching(socket::close)
                        continuation.resumeWithException(error as? IOException ?: IOException(error))
                    },
                )
            }
        }
    }

    private val buffer = ByteArray(BUFFER_SIZE)

    override suspend fun read(): ByteArray? = blocking(socket) {
        val count = input.read(buffer)
        if (count < 0) null else buffer.copyOf(count)
    }

    override suspend fun write(data: ByteArray) = blocking(socket) {
        output.write(data)
        output.flush()
    }

    override fun close() {
        runCatching(socket::close)
    }
}
