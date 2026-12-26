package org.abolestan.pulsios.link

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal sealed class HandshakeMessage {
    @Serializable
    @SerialName("greeting")
    data class Greeting(
        val viewerId: String,
        val viewerName: String,
        val version: Int = ViewerProtocol.VERSION,
    ) : HandshakeMessage()

    @Serializable
    @SerialName("pair")
    data class Pair(val commitment: String) : HandshakeMessage()

    @Serializable
    @SerialName("pairReply")
    data class PairReply(
        val publicKey: String,
        val nonce: String,
    ) : HandshakeMessage()

    @Serializable
    @SerialName("reveal")
    data class Reveal(
        val publicKey: String,
        val nonce: String,
    ) : HandshakeMessage()

    @Serializable
    @SerialName("resume")
    data class Resume(
        val deviceId: String,
        val publicKey: String,
        val nonce: String,
    ) : HandshakeMessage()

    @Serializable
    @SerialName("resumeReply")
    data class ResumeReply(
        val publicKey: String,
        val nonce: String,
        val proof: String,
    ) : HandshakeMessage()

    @Serializable
    @SerialName("resumeProof")
    data class ResumeProof(val proof: String) : HandshakeMessage()

    @Serializable
    @SerialName("refused")
    data object Refused : HandshakeMessage()
}
