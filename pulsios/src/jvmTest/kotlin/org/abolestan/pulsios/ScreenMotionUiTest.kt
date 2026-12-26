@file:OptIn(ExperimentalTestApi::class)

package org.abolestan.pulsios

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.abolestan.pulsios.sample.SampleInspector
import org.abolestan.pulsios.ui.PulsiosContent
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.InspectorSheet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScreenMotionUiTest {
    private companion object {
        const val TITLE = "Request Type"
        const val FRAME = 16L
        const val SETTLED = 2_000L
    }

    private fun inspector(
        isReduced: Boolean = false,
        block: ComposeUiTest.(InspectorController) -> Unit,
    ) {
        val controller = SampleInspector.controller()
        runBlocking { controller.store.awaitIdle() }
        runDesktopComposeUiTest(width = 402, height = 874) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(1f)) {
                    PulsiosContent(
                        controller = controller,
                        modifier = Modifier.requiredSize(402.dp, 874.dp),
                        isDark = false,
                        isReduced = isReduced,
                    )
                }
            }
            waitForIdle()
            mainClock.autoAdvance = false
            block(controller)
        }
    }

    private fun ComposeUiTest.left(text: String): Float =
        onNodeWithText(text).fetchSemanticsNode().boundsInRoot.left

    private fun ComposeUiTest.lefts(
        text: String,
        frames: Int = 8,
    ): List<Float> = List(frames) {
        mainClock.advanceTimeBy(FRAME)
        left(text)
    }

    private fun InspectorController.openTask() =
        open(InspectorRoute.Task(store.snapshot.value.tasks.first { it.url.endsWith("dispatches") }.id))

    @Test
    fun `push outcome should slide in from the right and settle`() = inspector { controller ->
        controller.openTask()
        mainClock.advanceTimeBy(3 * FRAME)
        val moving = lefts(TITLE)
        mainClock.advanceTimeBy(SETTLED)
        val settled = left(TITLE)

        assertEquals(moving.sortedDescending(), moving)
        assertTrue(moving.first() > moving.last())
        assertTrue(moving.last() > settled)
    }

    @Test
    fun `pop outcome should slide out before the page is removed`() = inspector { controller ->
        controller.openTask()
        mainClock.advanceTimeBy(SETTLED)
        val settled = left(TITLE)
        controller.backButtonClicked()
        mainClock.advanceTimeBy(6 * FRAME)
        assertTrue(left(TITLE) > settled)
        mainClock.advanceTimeBy(SETTLED)
        onNodeWithText(TITLE).assertDoesNotExist()
        onNodeWithText("9 Tasks").assertExists()
    }

    @Test
    fun `second back tap during pop outcome should not leave the page below`() = inspector { controller ->
        controller.openTask()
        controller.open(InspectorRoute.StoreDetails)
        mainClock.advanceTimeBy(SETTLED)
        repeat(2) {
            onNodeWithContentDescription("Back").performClick()
            mainClock.advanceTimeBy(2 * FRAME)
        }
        mainClock.advanceTimeBy(SETTLED)

        assertEquals(1, controller.routes.size)
    }

    @Test
    fun `route changes during a transition outcome should end on the last one`() = inspector { controller ->
        controller.openTask()
        mainClock.advanceTimeBy(4 * FRAME)
        controller.backButtonClicked()
        mainClock.advanceTimeBy(4 * FRAME)
        controller.open(InspectorRoute.StoreDetails)
        mainClock.advanceTimeBy(4 * FRAME)
        controller.backButtonClicked()
        controller.openTask()
        mainClock.advanceTimeBy(SETTLED)

        onNodeWithText(TITLE).assertExists()
        onNodeWithText("9 Tasks").assertDoesNotExist()
    }

    @Test
    fun `reduced motion outcome should fade without sliding`() = inspector(isReduced = true) { controller ->
        controller.openTask()
        mainClock.advanceTimeBy(3 * FRAME)
        val moving = lefts(TITLE)
        mainClock.advanceTimeBy(SETTLED)

        assertTrue(moving.all { it == left(TITLE) })
    }

    @Test
    fun `sheet outcome should slide and close by dragging down`() = inspector { controller ->
        controller.sheet = InspectorSheet.SHARE
        mainClock.advanceTimeBy(4 * FRAME)
        val top = onNodeWithText("Share Logs").fetchSemanticsNode().boundsInRoot.top
        mainClock.advanceTimeBy(SETTLED)
        assertTrue(onNodeWithText("Share Logs").fetchSemanticsNode().boundsInRoot.top < top)

        onNodeWithText("Share Logs").performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, 25f)) }
            up()
        }
        mainClock.advanceTimeBy(SETTLED)

        assertNull(controller.sheet)
        onNodeWithText("Share Logs").assertDoesNotExist()
    }
}
