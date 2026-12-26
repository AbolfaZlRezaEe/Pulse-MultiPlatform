package org.abolestan.pulsios

import okio.Buffer
import okio.BufferedSink
import okio.BufferedSource
import okio.ByteString.Companion.encodeUtf8
import okio.buffer
import okio.sink
import okio.source
import java.net.InetAddress
import java.net.ServerSocket
import java.util.zip.Deflater
import kotlin.concurrent.thread

class WebSocketTestServer(
    private val isCompressing: Boolean,
    private val session: WebSocketTestServer.() -> Unit,
) : AutoCloseable {
    private companion object {
        const val ACCEPT_MAGIC = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        const val TAIL_SIZE = 4
        const val CONTROL_OPCODE = 8
    }

    private val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
    private val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
    private lateinit var source: BufferedSource
    private lateinit var sink: BufferedSink

    val port: Int = server.localPort

    init {
        thread(isDaemon = true) {
            server.accept().use { socket ->
                source = socket.source().buffer()
                sink = socket.sink().buffer()
                handshake()
                runCatching { session() }
            }
        }
    }

    fun send(
        opcode: Int,
        payload: ByteArray,
        isFinal: Boolean = true,
        isFirst: Boolean = true,
    ) {
        val isData = opcode < CONTROL_OPCODE
        val isCompressed = isCompressing && isData && isFinal && isFirst
        val content = if (isCompressed) deflate(payload) else payload
        sink.writeByte((if (isFinal) 0x80 else 0) or (if (isCompressed) 0x40 else 0) or if (isFirst) opcode else 0)
        when {
            content.size < 126 -> sink.writeByte(content.size)
            content.size < 65_536 -> sink.writeByte(126).writeShort(content.size)
            else -> sink.writeByte(127).writeLong(content.size.toLong())
        }
        sink.write(content).flush()
    }

    fun skipFrame(): Int {
        val opcode = source.readByte().toInt() and 0x0f
        val length = when (val short = source.readByte().toInt() and 0x7f) {
            126 -> source.readShort().toLong() and 0xffff
            127 -> source.readLong()
            else -> short.toLong()
        }
        source.skip(length + 4)
        return opcode
    }

    override fun close() = server.close()

    private fun handshake() {
        var key = ""
        while (true) {
            val line = source.readUtf8LineStrict()
            if (line.isEmpty()) break
            if (line.startsWith("Sec-WebSocket-Key:", true)) key = line.substringAfter(':').trim()
        }
        sink.writeUtf8("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n")
        sink.writeUtf8("Sec-WebSocket-Accept: ${(key + ACCEPT_MAGIC).encodeUtf8().sha1().base64()}\r\n")
        if (isCompressing) sink.writeUtf8("Sec-WebSocket-Extensions: permessage-deflate\r\n")
        sink.writeUtf8("\r\n").flush()
    }

    private fun deflate(payload: ByteArray): ByteArray {
        val output = Buffer()
        val chunk = ByteArray(1_024)
        deflater.setInput(payload)
        while (true) {
            val count = deflater.deflate(chunk, 0, chunk.size, Deflater.SYNC_FLUSH)
            if (count == 0) break
            output.write(chunk, 0, count)
        }
        return output.readByteArray(output.size - TAIL_SIZE)
    }
}
