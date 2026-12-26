@file:OptIn(ExperimentalTestApi::class)

package org.abolestan.pulsios

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.display.ContentSettings
import org.abolestan.pulsios.display.DefaultInspectorDelegate
import org.abolestan.pulsios.display.FooterSettings
import org.abolestan.pulsios.display.HeaderSettings
import org.abolestan.pulsios.display.InspectorDelegate
import org.abolestan.pulsios.display.ListDisplaySettings
import org.abolestan.pulsios.display.RedactionField
import org.abolestan.pulsios.display.TaskField
import org.abolestan.pulsios.display.UrlComponent
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.query.ConsoleMode
import org.abolestan.pulsios.query.GroupKey
import org.abolestan.pulsios.sample.SampleInspector
import org.abolestan.pulsios.sample.SampleStreams
import org.abolestan.pulsios.stream.StreamEvent
import org.abolestan.pulsios.ui.PulsiosContent
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.component.SEARCH_FIELD_TAG
import org.abolestan.pulsios.ui.details.BODY_PREVIEW_TAG
import org.abolestan.pulsios.ui.details.DETAILS_LIST_TAG
import org.abolestan.pulsios.ui.sheet.PASSCODE_FIELD_TAG
import org.abolestan.pulsios.ui.state.DetailsTab
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.InspectorSheet
import org.abolestan.pulsios.ui.state.TextSource
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface

class ConsoleUiTest {
    private val shots = System.getProperty("inspector.shots")?.let(::File)

    private fun inspector(
        isDark: Boolean = false,
        locale: Locale = Locale.ENGLISH,
        delegate: InspectorDelegate = DefaultInspectorDelegate,
        block: ComposeUiTest.(InspectorController) -> Unit,
    ) {
        Locale.setDefault(locale)
        val controller = SampleInspector.controller(delegate = delegate)
        runBlocking { controller.store.awaitIdle() }
        runDesktopComposeUiTest(width = 1206, height = 2622) {
            setContent {
                CompositionLocalProvider(LocalDensity provides Density(3f)) {
                    PulsiosContent(
                        controller = controller,
                        modifier = Modifier.requiredSize(402.dp, 874.dp),
                        isDark = isDark,
                    )
                }
            }
            waitForIdle()
            block(controller)
        }
    }

    private fun ComposeUiTest.shot(name: String) {
        waitForIdle()
        val directory = shots ?: return
        directory.mkdirs()
        Thread.sleep(300)
        waitForIdle()
        val roots = onAllNodes(isRoot())
        val surface = Surface.makeRasterN32Premul(1206, 2622)
        repeat(roots.fetchSemanticsNodes().size) {
            val bitmap = roots[it].captureToImage().asSkiaBitmap()
            surface.canvas.drawImage(Image.makeFromBitmap(bitmap), 0f, 0f)
        }
        File(directory, "$name.png").writeBytes(
            surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes,
        )
    }

    @Test
    fun `console outcome should list tasks and open the inspector`() = inspector { controller ->
        onNodeWithText("9 Tasks").assertExists()
        shot("01_console")
        onNodeWithText("dispatches", substring = true).performClick()
        waitForIdle()
        onNodeWithText("Request Type").assertExists()
        assertEquals(1, controller.routes.size)
        shot("10_inspector")
        onNodeWithText("Response").performClick()
        waitForIdle()
        shot("11_response_tab")
        onNodeWithText("Body").performClick()
        waitForIdle()
        onNodeWithText("\"message\"", substring = true).assertExists()
        shot("23_response_body")
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
        onNodeWithText("9 Tasks").assertExists()
    }

    @Test
    fun `menu and grouping outcome should section the list`() = inspector { controller ->
        onNodeWithContentDescription("More").performClick()
        onNodeWithText("Remove Logs").assertExists()
        shot("02_menu")
        onNodeWithText("Group By").performClick()
        onNodeWithText("Host").performClick()
        waitForIdle()
        assertEquals(GroupKey.HOST, controller.settings.groupKey)
        onNode(hasText("github.com") and hasText("1")).assertExists()
        shot("05_grouped")
    }

    @Test
    fun `typing in search outcome should show occurrences`() = inspector {
        onNodeWithTag(SEARCH_FIELD_TAG).performTextInput("octocat")
        waitUntil(timeoutMillis = 5000) {
            onAllNodesWithText("Response Body (", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        shot("31_search")
    }

    @Test
    fun `new matching request during search outcome should offer to show it`() = inspector { controller ->
        onNodeWithTag(SEARCH_FIELD_TAG).performTextInput("octocat")
        waitUntil(timeoutMillis = 5000) {
            onAllNodesWithText("Response Body (", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        NetworkRecorder(controller.store).start(
            RequestRecord(url = "https://api.github.com/users/octocat", method = "GET"),
        )
        waitUntil(timeoutMillis = 5000) {
            onAllNodesWithText("Show 1 New Results").fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText("Show 1 New Results").performClick()
        waitUntil(timeoutMillis = 5000) {
            onAllNodesWithText("Show 1 New Results").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun `json node outcome should collapse and expand`() = inspector { controller ->
        val task = controller.store.snapshot.value.tasks.first { it.url.endsWith("labels") }
        controller.open(InspectorRoute.Text(task.id, TextSource.RESPONSE_BODY))
        waitUntil(timeoutMillis = 5000) {
            onAllNodesWithContentDescription("Collapse").fetchSemanticsNodes().isNotEmpty()
        }
        onAllNodesWithContentDescription("Collapse")[1].performClick()
        onNodeWithContentDescription("Expand").assertExists()
        onNodeWithText("octocat/Hello-World", substring = true).assertExists()
        onNodeWithText("\"login\"", substring = true).assertDoesNotExist()
        shot("25_json_collapsed")
        onNodeWithContentDescription("Expand").performClick()
        onNodeWithText("\"login\"", substring = true).assertExists()
    }

    @Test
    fun `sheets outcome should open filters sessions share and settings`() = inspector { controller ->
        controller.sheet = InspectorSheet.FILTERS
        onNodeWithText("Status Code").assertExists()
        shot("40_filters")
        controller.sheet = InspectorSheet.SESSIONS
        onNodeWithText("Current").assertExists()
        shot("45_sessions")
        controller.sheet = InspectorSheet.SHARE
        onNodeWithText("Share Logs").assertExists()
        shot("46_share")
        controller.sheet = InspectorSheet.SETTINGS
        onNodeWithText("Store Info").performClick()
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("Statistics").fetchSemanticsNodes().isNotEmpty() }
        shot("48_store")
    }

    @Test
    fun `detail screens outcome should render`() = inspector { controller ->
        val task = controller.store.snapshot.value.tasks.first { it.url.endsWith("dispatches") }
        controller.open(InspectorRoute.Task(task.id))
        controller.open(InspectorRoute.Metrics(task.id))
        onNodeWithText("Network Load").assertExists()
        shot("12_metrics")
        controller.open(InspectorRoute.Transaction(task.id, 0))
        onNodeWithText("Transaction Details").assertExists()
        shot("14_transaction")
        controller.open(InspectorRoute.Text(task.id, TextSource.CURL))
        onNodeWithText("cURL Representation").assertExists()
        shot("16_curl")
        controller.open(InspectorRoute.Cookies(task.id, false))
        onNodeWithText("Response Cookies").assertExists()
        shot("24_cookies")
    }

    @Test
    fun `persian system language outcome should keep the console in english`() {
        inspector(locale = Locale.forLanguageTag("fa-IR")) {
            onNodeWithText("9 Tasks").assertExists()
            onNodeWithText("Filters").assertExists()
            shot("fa_locale_console")
        }
        Locale.setDefault(Locale.ENGLISH)
    }

    @Test
    fun `tabs outcome should switch the console mode and the details section`() = inspector { controller ->
        onNodeWithText("Logs").performClick()
        onNodeWithText("3 Logs").assertExists()
        assertEquals(ConsoleMode.LOGS, controller.settings.mode)
        onNodeWithText("All").performClick()
        onNodeWithText("12 Items").assertExists()
        onNodeWithText("Network").performClick()
        onNodeWithText("Errors only").performClick()
        assertEquals(true, controller.isOnlyErrors)
        controller.open(InspectorRoute.Task(controller.task("dispatches").id))
        onNodeWithText("Duration").assertExists()
        waitUntil(timeoutMillis = 5000) { onAllNodesWithTag(BODY_PREVIEW_TAG).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Metrics").performClick()
        assertEquals(DetailsTab.METRICS, controller.detailsTab)
        shot("13_metrics_tab")
    }

    @Test
    fun `dark theme outcome should render`() = inspector(isDark = true) { controller ->
        shot("dark_01_console")
        val task = controller.store.snapshot.value.tasks.first { it.url.endsWith("dispatches") }
        controller.open(InspectorRoute.Task(task.id))
        shot("dark_10_inspector")
        onNodeWithText("Response").performClick()
        shot("dark_11_response_tab")
    }

    private fun InspectorController.task(suffix: String) =
        store.snapshot.value.tasks.first { it.url.endsWith(suffix) }

    @Test
    fun `decoding error outcome should highlight the failing value and explain it`() = inspector { controller ->
        val task = controller.task("/user")
        assertEquals("plan.seats", task.error?.decodingError?.formattedPath)
        controller.open(InspectorRoute.Task(task.id))
        onNodeWithText("Coding Path: plan.seats", substring = true).assertExists()
        shot("50_decoding_task")
        controller.open(InspectorRoute.Text(task.id, TextSource.RESPONSE_BODY))
        waitUntil(timeoutMillis = 5000) {
            onAllNodesWithText("unlimited", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        shot("51_decoding_body")
        onNodeWithText("unlimited", substring = true).performFirstLinkClick()
        onNodeWithText("Decoding Error").assertExists()
        shot("52_decoding_popup")
        onNodeWithText("OK").performClick()
        onNodeWithText("Decoding Error").assertDoesNotExist()
    }

    @Test
    fun `message details outcome should show source and metadata`() = inspector { controller ->
        val message = controller.store.snapshot.value.messages.first { it.label == "auth" }
        controller.open(InspectorRoute.MessageDetails(message.id))
        onNodeWithText("SampleTraffic.kt", substring = true).assertExists()
        onNodeWithText("Metadata").assertExists()
        onNodeWithText("screen").assertExists()
        shot("53_message_details")
    }

    @Test
    fun `message menu outcome should show and hide by label and level`() = inspector { controller ->
        controller.updateSettings { it.copy(mode = ConsoleMode.LOGS) }
        onNodeWithText("3 Logs").assertExists()
        shot("54_logs")
        onNodeWithText("Token will expire in 60 seconds").performTouchInput { longClick() }
        onNodeWithText("Hide").performClick()
        shot("55_hide_menu")
        onNodeWithText("Hide Label 'auth'").performClick()
        waitForIdle()
        assertEquals(setOf("auth"), controller.filters.hiddenLabels)
        onNodeWithText("Token will expire in 60 seconds").assertDoesNotExist()
        onNodeWithText("UIApplication.didFinishLaunching").performTouchInput { longClick() }
        onNodeWithText("Show").performClick()
        onNodeWithText("Show Level 'Info'").performClick()
        waitForIdle()
        assertEquals(setOf(LogLevel.INFO), controller.filters.levels)
    }

    @Test
    fun `show host outcome should replace the previous show filter`() = inspector { controller ->
        listOf("Nuke", "labels").forEach { path ->
            onAllNodesWithText(path, substring = true, ignoreCase = true)[0].performTouchInput { longClick() }
            onNodeWithText("Show").performClick()
            onAllNodesWithText("Host '", substring = true)[0].performClick()
            waitForIdle()
            assertEquals(1, controller.filters.customFilters.size)
        }
    }

    @Test
    fun `remote logging outcome should connect and offer open on mac`() = inspector { controller ->
        controller.sheet = InspectorSheet.SETTINGS
        shot("56_settings")
        onNodeWithText("Remote Logging").assertExists()
        controller.remoteLogger?.setEnabled(true)
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("MacBook Pro").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("MacBook Pro").performClick()
        onNodeWithText("Enter the password for 'MacBook Pro'.").assertExists()
        onNodeWithTag(PASSCODE_FIELD_TAG).performTextInput("1234")
        shot("57_password")
        onNodeWithText("Connect").performClick()
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("Connected").fetchSemanticsNodes().isNotEmpty() }
        shot("58_connected")
        controller.sheet = null
        controller.open(InspectorRoute.Task(controller.task("dispatches").id))
        onAllNodesWithContentDescription("More").onLast().performClick()
        onNodeWithText("Open on Mac").assertExists()
        shot("59_open_on_mac")
    }

    @Test
    fun `delegate outcome should change cells menus and details`() {
        val delegate = object : InspectorDelegate {
            override val displaySettings = ListDisplaySettings(
                header = HeaderSettings(fields = listOf(TaskField.ResponseContentType)),
                content = ContentSettings(components = setOf(UrlComponent.HOST, UrlComponent.PATH)),
                footer = FooterSettings(
                    fields = listOf(TaskField.StatusCode),
                    additionalFields = listOf(TaskField.RequestHeader("User-Agent")),
                ),
            )

            override fun menuEntries(task: NetworkTaskRecord) = listOf(MenuEntry.Action("Custom action") {})

            override fun detailsView(task: NetworkTaskRecord): @Composable () -> Unit = { BasicText("Custom section") }

            override fun redact(
                value: String,
                field: RedactionField,
                task: NetworkTaskRecord,
            ) = if (field is RedactionField.RequestHeader) "hidden" else value
        }
        inspector(delegate = delegate) { controller ->
            onAllNodesWithText("api.github.com/repos", substring = true)[0].assertExists()
            onAllNodesWithText("User-Agent: hidden")[0].assertExists()
            shot("60_custom_cells")
            controller.open(InspectorRoute.Task(controller.task("dispatches").id))
            onAllNodesWithContentDescription("More").onLast().performClick()
            onNodeWithText("Custom action").performClick()
            onNodeWithTag(DETAILS_LIST_TAG).performScrollToNode(hasText("Custom section"))
            onNodeWithText("Custom section").assertExists()
        }
    }

    @Test
    fun `sessions outcome should number runs and offer archives`() = inspector { controller ->
        controller.sheet = InspectorSheet.SESSIONS
        onNodeWithText("#1").assertExists()
        onNodeWithContentDescription("Open Archive").assertExists()
        shot("61_sessions")
    }

    @Test
    fun `stream outcome should list search and filter events live`() = inspector { controller ->
        val recorder = NetworkRecorder(controller.store)
        SampleStreams.fill(recorder)
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("13 Tasks").fetchSemanticsNodes().isNotEmpty() }
        shot("70_streams_console")
        val task = controller.task("transport=websocket")
        controller.open(InspectorRoute.Task(task.id))
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("Socket.IO", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("71_stream_task")
        controller.open(InspectorRoute.Stream(task.id))
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("join", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("72_stream_events")
        recorder.streamEvents(task.id) {
            listOf(StreamEvent(kind = StreamEventKind.EVENT, direction = StreamDirection.SENT, name = "typed-live"))
        }
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("typed-live", substring = true).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Received").performClick()
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("typed-live", substring = true).fetchSemanticsNodes().isEmpty() }
        onNodeWithText("All").performClick()
        onAllNodesWithTag(SEARCH_FIELD_TAG).onLast().performTextInput("general")
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("Alex", substring = true).fetchSemanticsNodes().isEmpty() }
        onNodeWithText("Ack ID: 7", substring = true).assertExists()
    }

    @Test
    fun `stream event outcome should show its payload and attributes`() = inspector { controller ->
        SampleStreams.fill(NetworkRecorder(controller.store))
        runBlocking { controller.store.awaitIdle() }
        val task = controller.task("broker.example.com:8883")
        controller.open(InspectorRoute.Stream(task.id))
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("home/kitchen/temperature", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("73_mqtt_events")
        onNodeWithText("home/kitchen/temperature", substring = true).performClick()
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("celsius", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("74_mqtt_event")
        controller.open(InspectorRoute.Text(task.id, TextSource.STREAM_EVENTS))
        waitUntil(timeoutMillis = 5000) { onAllNodesWithText("home/+/temperature", substring = true).fetchSemanticsNodes().isNotEmpty() }
        shot("75_stream_text")
    }
}
