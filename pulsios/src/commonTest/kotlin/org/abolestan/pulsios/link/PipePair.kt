package org.abolestan.pulsios.link

import kotlinx.coroutines.channels.Channel

internal class PipePair {
    private val toViewer = Channel<ByteArray>(Channel.UNLIMITED)
    private val toDevice = Channel<ByteArray>(Channel.UNLIMITED)

    val device = PipeChannel(incoming = toDevice, outgoing = toViewer)
    val viewer = PipeChannel(incoming = toViewer, outgoing = toDevice)
}
