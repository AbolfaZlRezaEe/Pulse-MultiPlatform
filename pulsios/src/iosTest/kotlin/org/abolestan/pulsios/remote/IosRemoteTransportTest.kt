package org.abolestan.pulsios.remote

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import platform.Network.nw_listener_cancel
import platform.Network.nw_listener_create
import platform.Network.nw_listener_get_port
import platform.Network.nw_listener_set_new_connection_handler
import platform.Network.nw_listener_set_queue
import platform.Network.nw_listener_set_state_changed_handler
import platform.Network.nw_listener_start
import platform.Network.nw_listener_state_ready
import platform.Network.nw_parameters_copy_default_protocol_stack
import platform.Network.nw_parameters_create
import platform.Network.nw_protocol_stack_set_transport_protocol
import platform.Network.nw_tcp_create_options
import platform.darwin.dispatch_queue_create
import kotlin.test.Test
import kotlin.test.assertContentEquals

class IosRemoteTransportTest {
    private companion object {
        const val QUEUE = "org.abolestan.pulsios.test"
        const val TIMEOUT_MILLIS = 10_000L
    }

    @Test
    fun `plain connection outcome should carry several messages both ways`() = runBlocking(Dispatchers.Default) {
        val queue = dispatch_queue_create(QUEUE, null)
        val parameters = nw_parameters_create()
        nw_protocol_stack_set_transport_protocol(
            nw_parameters_copy_default_protocol_stack(parameters),
            nw_tcp_create_options(),
        )
        val listener = nw_listener_create(parameters)
        val port = CompletableDeferred<Int>()
        val accepted = CompletableDeferred<IosRemoteChannel>()
        nw_listener_set_queue(listener, queue)
        nw_listener_set_state_changed_handler(listener) { state, _ ->
            if (state == nw_listener_state_ready) port.complete(nw_listener_get_port(listener).toInt())
        }
        nw_listener_set_new_connection_handler(listener) { connection ->
            accepted.complete(IosRemoteChannel(connection, queue))
        }
        nw_listener_start(listener)

        withTimeout(TIMEOUT_MILLIS) {
            val server = async { accepted.await().also { it.open() } }
            val client = IosRemoteTransport().connect(
                RemoteServer(name = "local", host = "127.0.0.1", port = port.await()),
                null,
            )
            val peer = server.await()
            listOf("first", "second", "third").map { it.encodeToByteArray() }.forEach { message ->
                client.write(message)
                assertContentEquals(message, peer.read())
                peer.write(message)
                assertContentEquals(message, client.read())
            }
            client.close()
            peer.close()
        }
        nw_listener_cancel(listener)
    }
}
