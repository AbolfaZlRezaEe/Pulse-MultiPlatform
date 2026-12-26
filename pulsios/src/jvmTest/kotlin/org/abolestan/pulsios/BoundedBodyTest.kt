package org.abolestan.pulsios

import org.abolestan.pulsios.capture.BoundedBody
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoundedBodyTest {
    @Test
    fun `appended bytes outcome should keep their order and reset should empty them`() {
        val body = BoundedBody(limit = 100)

        body.append(byteArrayOf(1, 2))
        body.append(byteArrayOf(3))
        body.append(byteArrayOf(4, 5))

        assertContentEquals(byteArrayOf(1, 2, 3, 4, 5), body.bytes())
        body.reset()
        assertEquals(0L, body.size)
        assertContentEquals(byteArrayOf(), body.bytes())
    }

    @Test
    fun `body over the limit outcome should hide bytes and keep counting`() {
        val body = BoundedBody(limit = 3)

        body.append(byteArrayOf(1, 2))
        body.append(byteArrayOf(3, 4))

        assertNull(body.bytes())
        assertEquals(4L, body.size)
        assertFalse(body.isComplete)
    }

    @Test
    fun `concurrent append and read outcome should return only appended bytes`() {
        val body = BoundedBody(limit = 100_000)
        val writer = thread {
            repeat(20_000) { body.append(byteArrayOf(1)) }
        }

        while (writer.isAlive) {
            val bytes = assertNotNull(body.bytes())
            assertTrue(bytes.all { it == 1.toByte() })
        }
        writer.join()

        assertEquals(20_000L, body.size)
    }
}
