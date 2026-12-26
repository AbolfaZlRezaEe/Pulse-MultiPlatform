package org.abolestan.pulsios.capture

import okhttp3.Call
import okhttp3.EventListener

internal class ChainedEventListenerFactory(
    private val host: EventListener.Factory,
    private val inspector: EventListener.Factory,
) : EventListener.Factory {
    override fun create(call: Call): EventListener = host.create(call) + inspector.create(call)
}
