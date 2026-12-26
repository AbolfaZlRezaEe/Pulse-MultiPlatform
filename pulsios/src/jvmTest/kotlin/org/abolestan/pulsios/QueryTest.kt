package org.abolestan.pulsios

import kotlinx.coroutines.runBlocking
import org.abolestan.pulsios.export.ShareFormat
import org.abolestan.pulsios.export.curlCommand
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatDuration
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.query.ConsoleMode
import org.abolestan.pulsios.query.filter.CustomField
import org.abolestan.pulsios.query.filter.CustomFilter
import org.abolestan.pulsios.query.GroupKey
import org.abolestan.pulsios.query.filter.MatchKind
import org.abolestan.pulsios.query.filter.MatchRule
import org.abolestan.pulsios.query.SortKey
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.query.filter.TextMatcher
import org.abolestan.pulsios.query.grouped
import org.abolestan.pulsios.sample.SampleInspector
import org.abolestan.pulsios.search.SearchEngine
import org.abolestan.pulsios.search.SearchScope
import org.abolestan.pulsios.ui.state.InspectorController
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QueryTest {
    private fun controller(): InspectorController = SampleInspector.controller().also {
        runBlocking { it.store.awaitIdle() }
    }

    private fun InspectorController.current() = query(store.snapshot.value).content().entries

    private fun List<InspectorEntry>.tasks() = filterIsInstance<InspectorEntry.Task>().map { it.task }

    @Test
    fun `filters outcome should combine status method and custom filters`() {
        val controller = controller()
        assertEquals(9, controller.current().size)

        controller.filters = controller.filters.copy(statusMin = "400", statusMax = "599")
        assertEquals(2, controller.current().size)

        controller.filters = controller.filters.copy(method = "POST")
        assertEquals(1, controller.current().size)

        controller.filtersResetClicked()
        controller.filters = controller.filters.copy(
            customFilters = listOf(
                CustomFilter(
                    id = "1",
                    field = CustomField.HOST,
                    value = "api.github.com",
                    options = StringOptions(rule = MatchRule.MATCHES),
                    isInverted = true,
                ),
            ),
        )
        assertEquals(2, controller.current().size)
    }

    @Test
    fun `errors toggle and log mode outcome should narrow the list`() {
        val controller = controller()
        controller.isOnlyErrors = true
        assertEquals(4, controller.current().size)

        controller.isOnlyErrors = false
        controller.modeSelected(ConsoleMode.LOGS)
        assertEquals(3, controller.current().size)
        controller.modeSelected(ConsoleMode.NETWORK)
    }

    @Test
    fun `sorting and grouping outcome should order entries`() {
        val controller = controller()
        controller.sortSelected(SortKey.DURATION)
        assertEquals(1300, controller.current().tasks().first().durationMillis)

        val sections = grouped(controller.current(), GroupKey.HOST, controller.store.snapshot.value.sessions)
        assertEquals(
            listOf("api.github.com", "github.com", "objects-origin.githubusercontent.com"),
            sections.map { it.title },
        )
        controller.sortSelected(SortKey.DATE)
    }

    @Test
    fun `matcher outcome should honour kind rule and case`() {
        assertTrue(TextMatcher("HELLO").matches("say hello"))
        assertFalse(TextMatcher("HELLO", StringOptions(isCaseSensitive = true)).matches("say hello"))
        assertTrue(TextMatcher("h*o", StringOptions(kind = MatchKind.WILDCARD)).matches("hello"))
        assertFalse(TextMatcher("ell", StringOptions(rule = MatchRule.WORD)).matches("hello"))
        assertTrue(TextMatcher("say lo", StringOptions(kind = MatchKind.WORDS)).matches("say hello"))
        assertFalse(TextMatcher("(", StringOptions(kind = MatchKind.REGEX)).isValid)
    }

    @Test
    fun `search outcome should report url and body occurrences`() {
        val controller = controller()
        val engine = SearchEngine(
            term = "octocat",
            options = StringOptions(),
            scopes = setOf(SearchScope.URL, SearchScope.RESPONSE_BODY),
            streamEvents = controller.store::storedStreamEvents,
        ) { session, body -> controller.store.readBody(session, body?.fileName) }

        val results = controller.current().mapNotNull(engine::search)

        assertEquals(1, results.size)
        assertEquals("octocat", results.single().occurrences.first().match)
    }

    @Test
    fun `message search outcome should respect the message scope`() {
        val controller = controller()
        controller.modeSelected(ConsoleMode.LOGS)
        val term = controller.current().filterIsInstance<InspectorEntry.Message>().first().message.text
        val messageEngine = SearchEngine(
            term = term,
            options = StringOptions(),
            scopes = setOf(SearchScope.MESSAGE),
            streamEvents = controller.store::storedStreamEvents,
        ) { _, _ -> null }
        val urlEngine = SearchEngine(
            term = term,
            options = StringOptions(),
            scopes = setOf(SearchScope.URL),
            streamEvents = controller.store::storedStreamEvents,
        ) { _, _ -> null }

        assertTrue(controller.current().mapNotNull(messageEngine::search).isNotEmpty())
        assertTrue(controller.current().mapNotNull(urlEngine::search).isEmpty())
        controller.modeSelected(ConsoleMode.NETWORK)
    }

    @Test
    fun `exporters outcome should produce every format without secrets`(): Unit = runBlocking {
        val controller = controller()
        val entries = controller.current()

        ShareFormat.entries.forEach { format ->
            val data = controller.exporter.data(entries, format)
            assertTrue(data.isNotEmpty(), format.name)
            val text = data.decodeToString()
            assertFalse("hunter2" in text, format.name)
            assertFalse("Bearer secret" in text, format.name)
        }
        assertContains(controller.exporter.data(entries, ShareFormat.HAR).decodeToString(), "\"version\":\"1.2\"")
        assertEquals("%PDF", controller.exporter.data(entries, ShareFormat.PDF).copyOf(4).decodeToString())
        assertTrue(controller.platform.pdfPages(controller.exporter.data(entries, ShareFormat.PDF)).isNotEmpty())
    }

    @Test
    fun `curl outcome should escape quotes`() {
        val controller = controller()
        val task = controller.current().tasks().first { it.method == "POST" }

        val command = curlCommand(task, controller.body(task, true))

        assertContains(command, "curl -v")
        assertContains(command, "-X POST")
        assertContains(command, "\\\"name\\\"")
    }

    @Test
    fun `formatters outcome should match the reference`() {
        assertEquals("720 ms", formatDuration(720))
        assertEquals("1.3 s", formatDuration(1300))
        assertEquals("86 bytes", formatBytes(86))
        assertEquals("1 KB", formatBytes(1200))
        assertEquals("0 bytes", formatBytes(0))
    }
}
