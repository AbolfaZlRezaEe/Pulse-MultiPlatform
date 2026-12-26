package org.abolestan.pulsios.link

import dev.whyoleg.cryptography.DelicateCryptographyApi
import dev.whyoleg.cryptography.operations.IvAuthenticatedCipher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(DelicateCryptographyApi::class)
internal class SecureChannel private constructor(
    private val frames: LinkFrames,
    private val sending: IvAuthenticatedCipher,
    private val receiving: IvAuthenticatedCipher,
) {
    companion object {
        private const val TO_VIEWER = "device to viewer"
        private const val TO_DEVICE = "viewer to device"

        suspend fun create(
            frames: LinkFrames,
            secret: ByteArray,
            transcript: ByteArray,
            isDevice: Boolean,
        ): SecureChannel {
            val toViewer = LinkCrypto.cipher(LinkCrypto.derive(secret, transcript, TO_VIEWER))
            val toDevice = LinkCrypto.cipher(LinkCrypto.derive(secret, transcript, TO_DEVICE))
            return SecureChannel(
                frames = frames,
                sending = if (isDevice) toViewer else toDevice,
                receiving = if (isDevice) toDevice else toViewer,
            )
        }
    }

    private val writing = Mutex()
    private var sent = 0L
    private var received = 0L

    suspend fun send(message: ViewerMessage) {
        val plain = ViewerProtocol.json.encodeToString(ViewerMessage.serializer(), message).encodeToByteArray()
        writing.withLock {
            frames.write(sending.encryptWithIv(LinkCrypto.iv(sent++), plain))
        }
    }

    suspend fun receive(
        limit: Int = ViewerProtocol.FRAME_LIMIT,
        silenceMillis: Long? = null,
    ): ViewerMessage {
        val frame = frames.read(limit, silenceMillis)
        val plain = receiving.decryptWithIv(LinkCrypto.iv(received++), frame)
        return ViewerProtocol.json.decodeFromString(ViewerMessage.serializer(), plain.decodeToString())
    }

    fun close() = frames.close()
}
