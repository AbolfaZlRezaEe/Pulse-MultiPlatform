@file:OptIn(ExperimentalTestApi::class)

package org.abolestan.pulsios.benchmark

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.ui.PulsiosContent
import org.abolestan.pulsios.ui.console.CONSOLE_LIST_TAG
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.TextSource
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.DurationUnit
import kotlin.time.measureTime

class ConsoleBenchmarkTest {
    private companion object {
        const val ENTRIES = 5_000
        const val LARGE_BODY = 5_000_000
        const val FRAMES = 300
        const val TRANSITIONS = 6
        const val TRANSITION_FRAMES = 40
        const val MOVES_PER_DRAG = 25
        const val DRAG_STEP = 60f
    }

    private val fixture = BenchmarkFixture()

    @AfterTest
    fun tearDown() = fixture.delete()

    private fun console(block: ComposeUiTest.(InspectorController) -> Unit) {
        val controller = InspectorController(fixture.store, fixture.platform)
        runDesktopComposeUiTest(width = 1206, height = 2622) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    PulsiosContent(
                        controller = controller,
                        modifier = Modifier.requiredSize(402.dp, 874.dp),
                        isDark = false,
                    )
                }
            }
            waitUntil(timeoutMillis = 20_000) {
                onAllNodesWithText("Filters").fetchSemanticsNodes().isNotEmpty()
            }
            mainClock.autoAdvance = false
            block(controller)
        }
    }

    private fun ComposeUiTest.frame(): Double =
        measureTime { mainClock.advanceTimeByFrame() }.toDouble(DurationUnit.MILLISECONDS)

    private fun report(
        name: String,
        frames: List<Double>,
    ) {
        val sorted = frames.sorted()
        println(
            "BENCHMARK $name: p50 ${"%.2f".format(sorted[sorted.size / 2])} ms, " +
                "p95 ${"%.2f".format(sorted[sorted.size * 95 / 100])} ms, max ${"%.2f".format(sorted.last())} ms",
        )
    }

    private fun ComposeUiTest.dragged(
        list: SemanticsNodeInteraction,
        count: Int,
    ): List<Double> = List(count) { index ->
        list.performTouchInput {
            if (index % MOVES_PER_DRAG == 0) {
                if (index > 0) up()
                down(Offset(centerX, height * 0.8f))
            }
            moveBy(Offset(0f, -DRAG_STEP))
        }
        frame()
    }

    @Test
    fun `scrolling outcome should stay smooth with thousands of entries`() {
        fixture.fill(ENTRIES)
        runBlocking { fixture.store.awaitIdle() }
        console {
            val list = onNodeWithTag(CONSOLE_LIST_TAG)
            dragged(list, FRAMES)
            list.performTouchInput { up() }
            report("scroll $ENTRIES entries", dragged(list, FRAMES))
            onNodeWithText("Filters").assertDoesNotExist()
        }
    }

    @Test
    fun `incoming traffic outcome should not block frames`() {
        fixture.fill(ENTRIES)
        runBlocking { fixture.store.awaitIdle() }
        console {
            repeat(60) { frame() }
            val frames = List(FRAMES) { index ->
                val id = fixture.recorder.start(RequestRecord(url = "https://api.example.com/live/$index", method = "GET"))
                fixture.recorder.complete(id, TaskCompletion(response = ResponseRecord(200)))
                Thread.sleep(4)
                frame()
            }
            report("frames under traffic", frames)
        }
    }

    @Test
    fun `opening and closing outcome should stay smooth over thousands of entries`() {
        fixture.fill(ENTRIES)
        runBlocking { fixture.store.awaitIdle() }
        console { controller ->
            repeat(60) { frame() }
            val id = controller.store.snapshot.value.tasks.last().id
            val frames = List(TRANSITIONS) {
                controller.open(InspectorRoute.Task(id))
                val opening = List(TRANSITION_FRAMES) { frame() }
                controller.backButtonClicked()
                opening + List(TRANSITION_FRAMES) { frame() }
            }
            report("open and close over $ENTRIES entries", frames.drop(1).flatten())
        }
    }

    @Test
    fun `large body outcome should open without blocking frames`() {
        val request = RequestRecord(url = "https://api.example.com/large", method = "GET")
        val id = fixture.recorder.start(request)
        fixture.recorder.complete(
            id,
            TaskCompletion(
                response = ResponseRecord(200, mapOf("Content-Type" to "application/json")),
                responseBody = fixture.json(LARGE_BODY),
            ),
        )
        runBlocking { fixture.store.awaitIdle() }
        console { controller ->
            controller.open(InspectorRoute.Text(id, TextSource.RESPONSE_BODY))
            val frames = mutableListOf<Double>()
            val total = measureTime {
                while (onAllNodesWithText("\"title\"", substring = true).fetchSemanticsNodes().isEmpty()) {
                    frames += frame()
                    Thread.sleep(8)
                    assertTrue(frames.size < 5_000)
                }
            }
            println("BENCHMARK 5 MB body shown after: ${total.inWholeMilliseconds} ms")
            report("5 MB body opening frames", frames)
            val list = onAllNodes(hasScrollToIndexAction()).onLast()
            val scrolling = dragged(list, FRAMES)
            val position = list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
            assertTrue(position > 0f)
            report("5 MB body scroll", scrolling)
        }
    }
}
