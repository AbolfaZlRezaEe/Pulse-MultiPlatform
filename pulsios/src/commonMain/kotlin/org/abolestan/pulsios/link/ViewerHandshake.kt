package org.abolestan.pulsios.link

import kotlin.io.encoding.Base64

internal class ViewerHandshake(
    frames: LinkFrames,
) {
    private val exchange = HandshakeFrames(frames)

    suspend fun greet(
        viewerId: String,
        viewerName: String,
    ) {
        exchange.send(HandshakeMessage.Greeting(viewerId, viewerName))
    }

    suspend fun request(): HandshakeMessage = exchange.receive()

    suspend fun pair(request: HandshakeMessage.Pair): LinkSession {
        val keys = LinkCrypto.keyPair()
        exchange.send(
            HandshakeMessage.PairReply(
                publicKey = Base64.encode(keys.publicKey),
                nonce = Base64.encode(LinkCrypto.nonce()),
            ),
        )
        val opening = exchange.hash()
        val reveal = exchange.receive() as? HandshakeMessage.Reveal ?: throw LinkException("Pairing stopped")
        val publicKey = Base64.decode(reveal.publicKey)
        val nonce = Base64.decode(reveal.nonce)
        val commitment = LinkCrypto.commitment(publicKey, nonce)
        if (!LinkCrypto.matches(commitment, Base64.decode(request.commitment))) {
            throw LinkException("Commitment does not match")
        }
        val secret = LinkCrypto.sharedSecret(keys, publicKey)
        val transcript = LinkCrypto.hash(opening, publicKey, nonce)
        return LinkSession(
            channel = SecureChannel.create(exchange.frames, secret, transcript, isDevice = false),
            pairingKey = LinkCrypto.derive(secret, transcript, "pairing"),
            code = LinkCrypto.code(transcript),
        )
    }

    suspend fun resume(
        request: HandshakeMessage.Resume,
        pairingKey: ByteArray,
    ): LinkSession {
        val opening = exchange.hash()
        val keys = LinkCrypto.keyPair()
        val nonce = LinkCrypto.nonce()
        val transcript = LinkCrypto.hash(opening, keys.publicKey, nonce)
        exchange.send(
            HandshakeMessage.ResumeReply(
                publicKey = Base64.encode(keys.publicKey),
                nonce = Base64.encode(nonce),
                proof = Base64.encode(LinkCrypto.proof(pairingKey, "viewer", transcript)),
            ),
        )
        val proof = exchange.receive() as? HandshakeMessage.ResumeProof ?: throw LinkException("Resume stopped")
        val expected = LinkCrypto.proof(pairingKey, "device", transcript)
        if (!LinkCrypto.matches(expected, Base64.decode(proof.proof))) throw LinkException("Wrong device key", true)
        val secret = LinkCrypto.sharedSecret(keys, Base64.decode(request.publicKey)) + pairingKey
        return LinkSession(
            channel = SecureChannel.create(exchange.frames, secret, transcript, isDevice = false),
            pairingKey = pairingKey,
        )
    }

    suspend fun refuse() {
        exchange.send(HandshakeMessage.Refused)
    }
}
