package org.abolestan.pulsios

import org.abolestan.pulsios.model.stream.StreamAttribute
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.stream.ServerSentEventDecoder
import org.abolestan.pulsios.stream.StreamEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ServerSentEventDecoderTest {
    private fun decoded(
        text: String,
        chunkSize: Int,
        payloadLimit: Long = 1_000,
    ): List<StreamEvent> {
        val decoder = ServerSentEventDecoder(payloadLimit)
        return text.encodeToByteArray().toList().chunked(chunkSize)
            .flatMap { decoder.feed(it.toByteArray()) } + decoder.finish()
    }

    @Test
    fun `any chunk size and line ending outcome should give the same events`() {
        val text = "\uFEFF: ping\nid: 1\nevent: chunk\nretry: 500\ndata: سلام\ndata:two\n\nevent: empty\n\ndata: last"
        val expected = listOf("|ping", "chunk|سلام\ntwo", "empty|", "message|last")

        listOf("\n", "\r", "\r\n").forEach { ending ->
            (1..text.length).forEach { size ->
                val events = decoded(text.replace("\n", ending), size)
                assertEquals(expected, events.map { "${it.name}|${it.payload.decodeToString()}" })
                assertEquals(StreamEventKind.COMMENT, events.first().kind)
                assertEquals("500", events[1].attributes[StreamAttribute.RETRY])
                assertEquals("1", events.last().attributes[StreamAttribute.ID])
            }
        }
    }

    @Test
    fun `oversized data outcome should keep the real size`() {
        val event = decoded("data: ${"a".repeat(5_000)}\n\ndata: next\n\n", 700)

        assertTrue(event.first().isTruncated)
        assertEquals(5_000, event.first().size)
        assertTrue(event.first().payload.size <= 1_000)
        assertEquals("next", event.last().payload.decodeToString())
    }
}
