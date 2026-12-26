package org.abolestan.pulsios.capture

import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.stream.WebSocketCapture

internal class WebSocketTraffic(
    recorder: NetworkRecorder,
    id: String,
    url: String,
    response: ResponseRecord,
) {
    private companion object {
        const val EXTENSIONS_HEADER = "sec-websocket-extensions"
        const val DEFLATE = "permessage-deflate"
        const val CLIENT_RESET = "client_no_context_takeover"
        const val SERVER_RESET = "server_no_context_takeover"
        const val DECODING_FAILED = "The frames could not be decoded: "
    }

    private val capture = WebSocketCapture(
        recorder = recorder,
        id = id,
        url = url,
    )
    private val extensions = response.headers.entries
        .firstOrNull { it.key.equals(EXTENSIONS_HEADER, ignoreCase = true) }
        ?.value
        .orEmpty()
    private val sentInflater = inflater(CLIENT_RESET)
    private val receivedInflater = inflater(SERVER_RESET)
    private val sent = WebSocketFrameDecoder(
        direction = StreamDirection.SENT,
        payloadLimit = recorder.streamPayloadLimit,
        inflater = sentInflater,
    )
    private val received = WebSocketFrameDecoder(
        direction = StreamDirection.RECEIVED,
        payloadLimit = recorder.streamPayloadLimit,
        inflater = receivedInflater,
    )
    private var isBroken = false

    init {
        capture.open(response)
    }

    val isClosed: Boolean
        get() = capture.isClosed

    fun sent(bytes: ByteArray) = decode(sent, bytes)

    fun received(bytes: ByteArray) = decode(received, bytes)


    private fun decode(
        decoder: WebSocketFrameDecoder,
        bytes: ByteArray,
    ) = capture.record {
        if (isBroken) return@record emptyList()
        runCatching { decoder.feed(bytes) }.getOrElse { error ->
            isBroken = true
            capture.fail(DECODING_FAILED + error)
            emptyList()
        }
    }

    private fun inflater(resetParameter: String): WebSocketInflater? =
        if (extensions.contains(DEFLATE, ignoreCase = true)) {
            WebSocketInflater(isContextKept = !extensions.contains(resetParameter, ignoreCase = true))
        } else {
            null
        }
}
