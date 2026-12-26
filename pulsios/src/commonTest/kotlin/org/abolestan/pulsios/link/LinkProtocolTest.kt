package org.abolestan.pulsios.link

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import okio.Buffer
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LinkProtocolTest {
    private companion object {
        const val VIEWER_ID = "viewer-1"
        const val DEVICE_ID = "device-1"
    }

    private suspend fun paired(pipes: PipePair): Pair<LinkSession, LinkSession> = coroutineScope {
        val viewer = async {
            val handshake = ViewerHandshake(LinkFrames(pipes.viewer))
            handshake.greet(VIEWER_ID, "Mac")
            handshake.pair(assertIs<HandshakeMessage.Pair>(handshake.request()))
        }
        val handshake = DeviceHandshake(LinkFrames(pipes.device))
        assertEquals(VIEWER_ID, handshake.greeting().viewerId)
        handshake.pair() to viewer.await()
    }

    private suspend fun resumed(
        pipes: PipePair,
        deviceKey: ByteArray,
        viewerKey: ByteArray,
    ): Pair<LinkSession, LinkSession> = coroutineScope {
        val viewer = async {
            val handshake = ViewerHandshake(LinkFrames(pipes.viewer))
            handshake.greet(VIEWER_ID, "Mac")
            val request = assertIs<HandshakeMessage.Resume>(handshake.request())
            runCatching { handshake.resume(request, viewerKey) }
        }
        val handshake = DeviceHandshake(LinkFrames(pipes.device))
        handshake.greeting()
        val device = runCatching { handshake.resume(DEVICE_ID, deviceKey) }
        if (device.isFailure) pipes.device.close()
        device.getOrThrow() to viewer.await().getOrThrow()
    }

    @Test
    fun `pairing outcome should give both sides the same code and key`() = runTest {
        val (device, viewer) = paired(PipePair())

        assertEquals(6, device.code.length)
        assertEquals(device.code, viewer.code)
        assertContentEquals(device.pairingKey, viewer.pairingKey)
        device.channel.send(ViewerMessage.Confirm)
        assertEquals(ViewerMessage.Confirm, viewer.channel.receive())
        viewer.channel.send(ViewerMessage.Pong)
        assertEquals(ViewerMessage.Pong, device.channel.receive())
    }

    @Test
    fun `two pairings outcome should give different codes and keys`() = runTest {
        val first = paired(PipePair()).first
        val second = paired(PipePair()).first

        assertFalse(first.pairingKey.contentEquals(second.pairingKey))
        assertNotEquals(first.code to second.code, second.code to first.code)
    }

    @Test
    fun `resume with the stored key outcome should open an encrypted channel`() = runTest {
        val key = paired(PipePair()).first.pairingKey
        val (device, viewer) = resumed(PipePair(), key, key)

        device.channel.send(ViewerMessage.Ping)

        assertEquals(ViewerMessage.Ping, viewer.channel.receive())
    }

    @Test
    fun `resume with another key outcome should be rejected`() = runTest {
        val key = paired(PipePair()).first.pairingKey
        val other = paired(PipePair()).first.pairingKey

        val failure = assertFails { resumed(PipePair(), key, other) }

        assertTrue(assertIs<LinkException>(failure).isRefused)
    }

    @Test
    fun `changed frame outcome should fail to decrypt`() = runTest {
        val pipes = PipePair()
        val (device, viewer) = paired(pipes)
        pipes.device.transform = { frame ->
            listOf(frame.copyOf().also { it[it.lastIndex] = (it[it.lastIndex] + 1).toByte() })
        }

        device.channel.send(ViewerMessage.Confirm)

        assertFails { viewer.channel.receive() }
    }

    @Test
    fun `replayed frame outcome should fail to decrypt`() = runTest {
        val pipes = PipePair()
        val (device, viewer) = paired(pipes)
        pipes.device.transform = { listOf(it, it) }

        device.channel.send(ViewerMessage.Confirm)

        assertEquals(ViewerMessage.Confirm, viewer.channel.receive())
        assertFails { viewer.channel.receive() }
    }

    @Test
    fun `reveal not matching the commitment outcome should stop pairing`() = runTest {
        val pipes = PipePair()
        coroutineScope {
            val viewer = async {
                val handshake = ViewerHandshake(LinkFrames(pipes.viewer))
                handshake.greet(VIEWER_ID, "Mac")
                runCatching { handshake.pair(assertIs<HandshakeMessage.Pair>(handshake.request())) }
            }
            val exchange = HandshakeFrames(LinkFrames(pipes.device))
            exchange.receive()
            val committed = LinkCrypto.keyPair()
            val swapped = LinkCrypto.keyPair()
            val nonce = LinkCrypto.nonce()
            exchange.send(HandshakeMessage.Pair(Base64.encode(LinkCrypto.commitment(committed.publicKey, nonce))))
            exchange.receive()
            exchange.send(HandshakeMessage.Reveal(Base64.encode(swapped.publicKey), Base64.encode(nonce)))

            assertTrue(viewer.await().isFailure)
        }
    }

    @Test
    fun `padded reveal outcome should not change the code`() = runTest {
        val pipes = PipePair()
        pipes.device.transform = { frame ->
            val text = frame.copyOfRange(4, frame.size).decodeToString()
            if ("\"reveal\"" in text) {
                val padded = "{\"padding\":\"1\"," + text.drop(1) + " "
                val content = padded.encodeToByteArray()
                listOf(Buffer().writeInt(content.size).write(content).readByteArray())
            } else {
                listOf(frame)
            }
        }

        val (device, viewer) = paired(pipes)

        assertEquals(device.code, viewer.code)
        assertContentEquals(device.pairingKey, viewer.pairingKey)
    }

    @Test
    fun `oversized frame outcome should be refused before reading it`() = runTest {
        val pipes = PipePair()
        pipes.device.write(byteArrayOf(0x7f, 0, 0, 0))

        assertFails { LinkFrames(pipes.viewer).read(ViewerProtocol.HANDSHAKE_FRAME_LIMIT) }
    }

    @Test
    fun `names from the other side outcome should not reach paths`() {
        assertFalse(ViewerProtocol.isIdentifier("../x"))
        assertFalse(ViewerProtocol.isFileName(".."))
        assertFalse(ViewerProtocol.isFileName("a/b"))
        assertTrue(ViewerProtocol.isFileName("0f8fad5b-d9cb.request"))
    }
}
