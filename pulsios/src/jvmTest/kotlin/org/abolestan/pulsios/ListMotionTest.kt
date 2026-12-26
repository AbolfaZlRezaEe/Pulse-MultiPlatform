package org.abolestan.pulsios

import org.abolestan.pulsios.ui.motion.ListMotion
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class ListMotionTest {
    private val time = TestTimeSource()
    private val motion = ListMotion(time)

    private fun updated(
        count: Int,
        structure: String = "a",
    ): Boolean {
        motion.update(count, structure)
        return motion.isAnimated
    }

    @Test
    fun `first content outcome should not animate`() = assertFalse(updated(5_000))

    @Test
    fun `single insert outcome should animate and a burst should not`() {
        updated(10)
        time += 1.seconds
        assertTrue(updated(11))
        time += 50.milliseconds
        assertFalse(updated(12))
        time += 1.seconds
        assertFalse(updated(500))
        time += 1.seconds
        assertTrue(updated(501))
    }

    @Test
    fun `restructuring outcome should animate any size`() {
        updated(5_000)
        assertTrue(updated(20, "b"))
    }
}
