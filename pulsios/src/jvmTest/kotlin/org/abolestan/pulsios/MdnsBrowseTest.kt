package org.abolestan.pulsios

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.abolestan.pulsios.remote.DesktopRemoteTransport
import org.abolestan.pulsios.remote.RemoteServer
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class MdnsBrowseTest {
    private companion object {
        const val SERVICE_TYPE = "_pulsios._tcp.local."
        const val PORT = 47632
        const val TYPE_OFFSET = 12
        val TIMEOUT = 10.seconds
    }

    @Test
    fun `answer with compressed names outcome should be listed as a server`() {
        DatagramSocket(InetSocketAddress("0.0.0.0", 0)).use { responder ->
            val serving = thread {
                val query = DatagramPacket(ByteArray(1_500), 1_500)
                runCatching {
                    responder.receive(query)
                    val answer = answer()
                    responder.send(DatagramPacket(answer, answer.size, query.socketAddress))
                }
            }
            val transport = DesktopRemoteTransport(
                serviceType = SERVICE_TYPE,
                destination = InetSocketAddress(InetAddress.getLoopbackAddress(), responder.localPort),
            )

            val servers = runBlocking {
                withTimeout(TIMEOUT) { transport.browse().first { it.isNotEmpty() } }
            }

            serving.join()
            assertEquals(
                listOf(
                    RemoteServer(
                        name = "My Mac",
                        isProtected = false,
                        host = "10.1.2.3",
                        port = PORT,
                    ),
                ),
                servers,
            )
        }
    }

    private fun answer(): ByteArray {
        val bytes = ByteArrayOutputStream()
        val output = DataOutputStream(bytes)
        fun label(value: String) {
            output.writeByte(value.length)
            output.writeBytes(value)
        }
        fun pointer(offset: Int) = output.writeShort(0xC000 or offset)
        fun record(
            type: Int,
            size: Int,
        ) {
            output.writeShort(type)
            output.writeShort(1)
            output.writeInt(120)
            output.writeShort(size)
        }
        listOf(0, 0x8400, 0, 3, 0, 0).forEach(output::writeShort)
        label("_pulsios")
        label("_tcp")
        label("local")
        output.writeByte(0)
        record(12, 9)
        val instance = output.size()
        label("My Mac")
        pointer(TYPE_OFFSET)
        pointer(instance)
        record(33, 12)
        output.writeInt(0)
        output.writeShort(PORT)
        val host = output.size()
        label("mac")
        pointer(TYPE_OFFSET + "_pulsios._tcp.".length)
        pointer(host)
        record(1, 4)
        output.write(byteArrayOf(10, 1, 2, 3))
        return bytes.toByteArray()
    }
}
