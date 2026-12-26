package org.abolestan.pulsios.link

internal class HandshakeFrames(
    val frames: LinkFrames,
) {
    private val transcript = mutableListOf<ByteArray>()

    suspend fun send(message: HandshakeMessage): ByteArray {
        val frame = encode(message)
        frames.write(frame)
        transcript += frame
        return frame
    }

    suspend fun receive(): HandshakeMessage {
        val frame = frames.read(ViewerProtocol.HANDSHAKE_FRAME_LIMIT)
        transcript += frame
        return decode(frame)
    }

    suspend fun hash(vararg extra: ByteArray): ByteArray = LinkCrypto.hash(*transcript.toTypedArray(), *extra)

    private fun encode(message: HandshakeMessage): ByteArray =
        ViewerProtocol.json.encodeToString(HandshakeMessage.serializer(), message).encodeToByteArray()

    private fun decode(frame: ByteArray): HandshakeMessage =
        ViewerProtocol.json.decodeFromString(HandshakeMessage.serializer(), frame.decodeToString())
}
