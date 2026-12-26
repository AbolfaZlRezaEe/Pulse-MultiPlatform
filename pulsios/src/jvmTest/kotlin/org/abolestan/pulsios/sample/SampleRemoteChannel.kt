package org.abolestan.pulsios.sample

import kotlinx.coroutines.channels.Channel
import org.abolestan.pulsios.remote.RemoteChannel
import org.abolestan.pulsios.remote.RemoteEncoder

class SampleRemoteChannel : RemoteChannel {
    private companion object {
        const val HELLO = """{"version":"5.0.0"}"""
        const val SERVER_HELLO = 1
        const val RESUME = 3
    }

    private val incoming = Channel<ByteArray>(Channel.UNLIMITED)
    private var isGreeted = false

    override suspend fun read(): ByteArray? = incoming.receiveCatching().getOrNull()

    override suspend fun write(data: ByteArray) {
        if (isGreeted) return
        isGreeted = true
        val encoder = RemoteEncoder()
        incoming.trySend(encoder.packet(SERVER_HELLO, HELLO.encodeToByteArray()))
        incoming.trySend(encoder.packet(RESUME))
    }

    override fun close() {
        incoming.close()
    }
}
