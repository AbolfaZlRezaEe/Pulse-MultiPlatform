package org.abolestan.pulsios.remote

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import okio.IOException
import platform.Foundation.NSData
import platform.Network.nw_connection_cancel
import platform.Network.nw_connection_receive
import platform.Network.nw_connection_send
import platform.Network.nw_connection_set_queue
import platform.Network.nw_connection_set_state_changed_handler
import platform.Network.nw_connection_start
import platform.Network.nw_connection_state_cancelled
import platform.Network.nw_connection_state_failed
import platform.Network.nw_connection_state_ready
import platform.Network.nw_connection_t
import platform.Network.nw_content_context_create
import platform.Network.nw_error_get_error_code
import platform.darwin.dispatch_data_create
import platform.darwin.dispatch_queue_t
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class IosRemoteChannel(
    private val connection: nw_connection_t,
    private val queue: dispatch_queue_t,
) : RemoteChannel {
    private companion object {
        const val BUFFER_SIZE = 65_535
        const val CONTEXT = "pulsios"
    }

    suspend fun open() = cancellable<Unit> { continuation ->
        nw_connection_set_queue(connection, queue)
        nw_connection_set_state_changed_handler(connection) { state, error ->
            if (!continuation.isActive) return@nw_connection_set_state_changed_handler
            when (state) {
                nw_connection_state_ready -> continuation.resume(Unit)
                nw_connection_state_failed, nw_connection_state_cancelled ->
                    continuation.resumeWithException(IOException("Connection failed ${nw_error_get_error_code(error)}"))
                else -> Unit
            }
        }
        nw_connection_start(connection)
    }

    override suspend fun read(): ByteArray? = cancellable { continuation ->
        nw_connection_receive(connection, 1.convert(), BUFFER_SIZE.convert()) { content, _, isComplete, error ->
            val data = content as? NSData
            when {
                !continuation.isActive -> Unit
                data != null && data.length > 0u -> continuation.resume(
                    data.bytes?.reinterpret<ByteVar>()?.readBytes(data.length.toInt()),
                )
                error != null -> continuation.resumeWithException(IOException("Connection was lost"))
                isComplete -> continuation.resume(null)
                else -> continuation.resume(ByteArray(0))
            }
        }
    }

    override suspend fun write(data: ByteArray) = cancellable<Unit> { continuation ->
        val content = data.usePinned {
            dispatch_data_create(it.addressOf(0), data.size.convert(), null, null)
        }
        nw_connection_send(connection, content, nw_content_context_create(CONTEXT), true) { error ->
            when {
                !continuation.isActive -> Unit
                error == null -> continuation.resume(Unit)
                else -> continuation.resumeWithException(IOException("Connection was lost"))
            }
        }
    }

    override fun close() = nw_connection_cancel(connection)

    private suspend fun <T> cancellable(block: (CancellableContinuation<T>) -> Unit): T =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { close() }
            block(continuation)
        }
}
