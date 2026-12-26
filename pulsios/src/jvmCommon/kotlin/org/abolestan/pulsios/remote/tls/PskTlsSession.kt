package org.abolestan.pulsios.remote.tls

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom

internal class PskTlsSession(
    input: InputStream,
    private val sink: OutputStream,
    private val key: ByteArray,
) {
    private companion object {
        const val VERSION = 0x0303
        const val CIPHER_SUITE = 0x00A8
        const val RENEGOTIATION_SIGNAL = 0x00FF
        const val EXTENDED_MASTER_SECRET = 0x0017
        const val RECORD_CHANGE_CIPHER = 20
        const val RECORD_ALERT = 21
        const val RECORD_HANDSHAKE = 22
        const val RECORD_DATA = 23
        const val CLIENT_HELLO = 1
        const val SERVER_HELLO = 2
        const val SERVER_KEY_EXCHANGE = 12
        const val SERVER_HELLO_DONE = 14
        const val CLIENT_KEY_EXCHANGE = 16
        const val FINISHED = 20
        const val RANDOM_SIZE = 32
        const val MASTER_SECRET_SIZE = 48
        const val VERIFY_SIZE = 12
        const val KEY_SIZE = 16
        const val SALT_SIZE = 4
        const val MESSAGE_HEADER_SIZE = 4
        const val RECORD_LIMIT = 16_384
        const val RECORD_OVERHEAD = 2_048
        const val MESSAGE_LIMIT = 65_536
    }

    private val source = DataInputStream(input.buffered())
    private val transcript = MessageDigest.getInstance("SHA-256")
    private var pendingMessages = ByteArray(0)
    private var reader: TlsRecordCipher? = null
    private var writer: TlsRecordCipher? = null

    val input: InputStream = RecordInput()
    val output: OutputStream = RecordOutput()

    fun handshake() {
        val clientRandom = ByteArray(RANDOM_SIZE).also(SecureRandom()::nextBytes)
        send(CLIENT_HELLO, clientHello(clientRandom))
        val serverHello = ByteBuffer.wrap(expect(SERVER_HELLO))
        check(serverHello.short.toInt() and 0xffff == VERSION) { "Unsupported TLS version" }
        val serverRandom = ByteArray(RANDOM_SIZE).also { serverHello.get(it) }
        val isExtendedSecret = readExtendedSecret(serverHello)
        var message = nextMessage()
        if (message.first == SERVER_KEY_EXCHANGE) message = nextMessage()
        check(message.first == SERVER_HELLO_DONE) { "Unexpected TLS message" }
        send(CLIENT_KEY_EXCHANGE, bytes { sized(ByteArray(0)) })

        val premaster = bytes {
            sized(ByteArray(key.size))
            sized(key)
        }
        val master = if (isExtendedSecret) {
            TlsRandomFunction.expand(premaster, "extended master secret", transcriptHash(), MASTER_SECRET_SIZE)
        } else {
            TlsRandomFunction.expand(premaster, "master secret", clientRandom + serverRandom, MASTER_SECRET_SIZE)
        }
        val keys = ByteBuffer.wrap(
            TlsRandomFunction.expand(
                secret = master,
                label = "key expansion",
                seed = serverRandom + clientRandom,
                size = (KEY_SIZE + SALT_SIZE) * 2,
            ),
        )
        fun take(size: Int) = ByteArray(size).also { keys.get(it) }
        val clientKey = take(KEY_SIZE)
        val serverKey = take(KEY_SIZE)
        val clientSalt = take(SALT_SIZE)
        val serverSalt = take(SALT_SIZE)

        writeRecord(RECORD_CHANGE_CIPHER, byteArrayOf(1))
        writer = TlsRecordCipher(clientKey, clientSalt)
        send(FINISHED, TlsRandomFunction.expand(master, "client finished", transcriptHash(), VERIFY_SIZE))

        val (type, body) = readRecord()
        check(type == RECORD_CHANGE_CIPHER && body.size == 1 && pendingMessages.isEmpty()) { "Unexpected TLS record" }
        reader = TlsRecordCipher(serverKey, serverSalt)
        val expected = TlsRandomFunction.expand(master, "server finished", transcriptHash(), VERIFY_SIZE)
        check(MessageDigest.isEqual(expected, expect(FINISHED))) { "Wrong server key" }
    }

    private fun clientHello(random: ByteArray): ByteArray = bytes {
        short(VERSION)
        write(random)
        write(0)
        sized(
            bytes {
                short(CIPHER_SUITE)
                short(RENEGOTIATION_SIGNAL)
            },
        )
        write(byteArrayOf(1, 0))
        sized(
            bytes {
                short(EXTENDED_MASTER_SECRET)
                short(0)
            },
        )
    }

    private fun readExtendedSecret(hello: ByteBuffer): Boolean {
        val sessionSize = hello.get().toInt() and 0xff
        hello.position(hello.position() + sessionSize)
        check(hello.short.toInt() and 0xffff == CIPHER_SUITE) { "Unsupported cipher suite" }
        check(hello.get().toInt() == 0) { "Unsupported compression" }
        if (hello.remaining() < Short.SIZE_BYTES) return false
        hello.short
        var isExtended = false
        while (hello.remaining() >= MESSAGE_HEADER_SIZE) {
            val type = hello.short.toInt() and 0xffff
            val size = hello.short.toInt() and 0xffff
            hello.position(hello.position() + size)
            if (type == EXTENDED_MASTER_SECRET) isExtended = true
        }
        return isExtended
    }

    private fun transcriptHash(): ByteArray = (transcript.clone() as MessageDigest).digest()

    private fun send(
        type: Int,
        body: ByteArray,
    ) {
        val message = bytes {
            write(type)
            write(body.size shr 16)
            short(body.size and 0xffff)
            write(body)
        }
        transcript.update(message)
        writeRecord(RECORD_HANDSHAKE, message)
        sink.flush()
    }

    private fun expect(type: Int): ByteArray {
        val (received, body) = nextMessage()
        check(received == type) { "Unexpected TLS message" }
        return body
    }

    private fun nextMessage(): Pair<Int, ByteArray> {
        while (true) {
            if (pendingMessages.size >= MESSAGE_HEADER_SIZE) {
                val header = ByteBuffer.wrap(pendingMessages).int
                val size = header and 0xffffff
                check(size <= MESSAGE_LIMIT) { "TLS message is too large" }
                val end = MESSAGE_HEADER_SIZE + size
                if (pendingMessages.size >= end) {
                    val message = pendingMessages.copyOf(end)
                    pendingMessages = pendingMessages.copyOfRange(end, pendingMessages.size)
                    transcript.update(message)
                    return (header ushr 24) to message.copyOfRange(MESSAGE_HEADER_SIZE, end)
                }
            }
            val (type, body) = readRecord()
            check(type == RECORD_HANDSHAKE) { "Unexpected TLS record" }
            pendingMessages += body
        }
    }

    private fun readRecord(): Pair<Int, ByteArray> {
        val type = source.readUnsignedByte()
        source.readUnsignedShort()
        val size = source.readUnsignedShort()
        check(size <= RECORD_LIMIT + RECORD_OVERHEAD) { "TLS record is too large" }
        val body = ByteArray(size).also(source::readFully)
        val plain = reader?.open(type, VERSION, body) ?: body
        if (type == RECORD_ALERT) {
            if (plain.getOrNull(1)?.toInt() == 0) return RECORD_ALERT to ByteArray(0)
            throw IOException("TLS alert ${plain.getOrNull(1)}")
        }
        return type to plain
    }

    private fun writeRecord(
        type: Int,
        plain: ByteArray,
    ) {
        val body = writer?.seal(type, VERSION, plain) ?: plain
        sink.write(
            bytes {
                write(type)
                short(VERSION)
                sized(body)
            },
        )
    }

    private fun bytes(block: ByteArrayOutputStream.() -> Unit): ByteArray =
        ByteArrayOutputStream().apply(block).toByteArray()

    private fun ByteArrayOutputStream.short(value: Int) {
        write(value shr Byte.SIZE_BITS)
        write(value)
    }

    private fun ByteArrayOutputStream.sized(value: ByteArray) {
        short(value.size)
        write(value)
    }

    private inner class RecordInput : InputStream() {
        private var data = ByteArray(0)
        private var position = 0

        override fun read(): Int {
            val single = ByteArray(1)
            return if (read(single, 0, 1) < 0) -1 else single[0].toInt() and 0xff
        }

        override fun read(
            target: ByteArray,
            offset: Int,
            length: Int,
        ): Int {
            while (position == data.size) {
                val (type, body) = readRecord()
                if (type == RECORD_ALERT) return -1
                if (type != RECORD_DATA) throw IOException("Unexpected TLS record")
                data = body
                position = 0
            }
            val count = minOf(length, data.size - position)
            data.copyInto(target, offset, position, position + count)
            position += count
            return count
        }
    }

    private inner class RecordOutput : OutputStream() {
        override fun write(value: Int) = write(byteArrayOf(value.toByte()))

        override fun write(
            source: ByteArray,
            offset: Int,
            length: Int,
        ) {
            for (start in offset until offset + length step RECORD_LIMIT) {
                writeRecord(RECORD_DATA, source.copyOfRange(start, minOf(start + RECORD_LIMIT, offset + length)))
            }
        }

        override fun flush() = sink.flush()
    }
}
