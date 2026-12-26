package org.abolestan.pulsios.link

import kotlin.io.encoding.Base64

internal class DeviceHandshake(
    frames: LinkFrames,
) {
    private val exchange = HandshakeFrames(frames)

    suspend fun greeting(): HandshakeMessage.Greeting {
        val greeting = exchange.receive() as? HandshakeMessage.Greeting ?: throw LinkException("Not a viewer")
        if (greeting.version != ViewerProtocol.VERSION) throw LinkException("Unsupported viewer version")
        if (!ViewerProtocol.isIdentifier(greeting.viewerId)) throw LinkException("Not a viewer")
        return greeting.copy(viewerName = ViewerProtocol.name(greeting.viewerName))
    }

    suspend fun pair(): LinkSession {
        val keys = LinkCrypto.keyPair()
        val nonce = LinkCrypto.nonce()
        exchange.send(HandshakeMessage.Pair(Base64.encode(LinkCrypto.commitment(keys.publicKey, nonce))))
        val reply = exchange.receive() as? HandshakeMessage.PairReply ?: throw LinkException("Pairing refused", true)
        val opening = exchange.hash()
        exchange.send(HandshakeMessage.Reveal(Base64.encode(keys.publicKey), Base64.encode(nonce)))
        val secret = LinkCrypto.sharedSecret(keys, Base64.decode(reply.publicKey))
        val transcript = LinkCrypto.hash(opening, keys.publicKey, nonce)
        return LinkSession(
            channel = SecureChannel.create(exchange.frames, secret, transcript, isDevice = true),
            pairingKey = LinkCrypto.derive(secret, transcript, "pairing"),
            code = LinkCrypto.code(transcript),
        )
    }

    suspend fun resume(
        deviceId: String,
        pairingKey: ByteArray,
    ): LinkSession {
        val keys = LinkCrypto.keyPair()
        exchange.send(
            HandshakeMessage.Resume(
                deviceId = deviceId,
                publicKey = Base64.encode(keys.publicKey),
                nonce = Base64.encode(LinkCrypto.nonce()),
            ),
        )
        val opening = exchange.hash()
        val reply = exchange.receive() as? HandshakeMessage.ResumeReply ?: throw LinkException("Not recognized", true)
        val publicKey = Base64.decode(reply.publicKey)
        val transcript = LinkCrypto.hash(opening, publicKey, Base64.decode(reply.nonce))
        val expected = LinkCrypto.proof(pairingKey, "viewer", transcript)
        if (!LinkCrypto.matches(expected, Base64.decode(reply.proof))) throw LinkException("Wrong viewer key", true)
        exchange.send(HandshakeMessage.ResumeProof(Base64.encode(LinkCrypto.proof(pairingKey, "device", transcript))))
        val secret = LinkCrypto.sharedSecret(keys, publicKey) + pairingKey
        return LinkSession(
            channel = SecureChannel.create(exchange.frames, secret, transcript, isDevice = true),
            pairingKey = pairingKey,
        )
    }
}
