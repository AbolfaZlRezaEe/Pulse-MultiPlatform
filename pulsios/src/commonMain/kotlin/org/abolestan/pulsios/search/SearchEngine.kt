package org.abolestan.pulsios.search

import org.abolestan.pulsios.export.streamTranscript
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.format.formatBody
import org.abolestan.pulsios.format.textOrNull
import org.abolestan.pulsios.model.BodyRecord
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.query.filter.MatchKind
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.query.filter.TextMatcher

internal class SearchEngine(
    term: String,
    options: StringOptions,
    private val scopes: Set<SearchScope>,
    private val streamEvents: (NetworkTaskRecord) -> List<StreamEventRecord>,
    private val readBody: (sessionId: String, body: BodyRecord?) -> ByteArray?,
) {
    private companion object {
        const val MATCH_LIMIT = 500
        const val PREFIX_LENGTH = 20
        const val EXTENDED_PREFIX_LENGTH = 50
        const val SUFFIX_LENGTH = 120
        val literalSeparator = Regex("[^A-Za-z0-9]+")
    }

    private val matcher = TextMatcher(term, options)
    private val literal = if (options.kind == MatchKind.TEXT) {
        term.split(literalSeparator).maxByOrNull { it.length }.orEmpty()
    } else {
        ""
    }

    fun search(entry: InspectorEntry): SearchResult? = when (entry) {
        is InspectorEntry.Task -> searchTask(entry)
        is InspectorEntry.Message -> {
            val occurrences = if (SearchScope.MESSAGE in scopes) {
                occurrences(SearchScope.MESSAGE, entry.message.text)
            } else {
                emptyList()
            }
            if (occurrences.isEmpty()) null else SearchResult(entry, emptyList(), emptyList())
        }
    }

    private fun searchTask(entry: InspectorEntry.Task): SearchResult? {
        val task = entry.task
        val urlRanges = if (SearchScope.URL in scopes) matcher.ranges(task.url, MATCH_LIMIT) else emptyList()
        val occurrences = SearchScope.entries
            .filter { it in scopes && it != SearchScope.URL && it != SearchScope.MESSAGE }
            .flatMap { occurrences(it, content(task, it)) }
        if (urlRanges.isEmpty() && occurrences.isEmpty()) return null
        return SearchResult(entry, urlRanges, occurrences)
    }

    private fun content(
        task: NetworkTaskRecord,
        scope: SearchScope,
    ): String = when (scope) {
        SearchScope.RESPONSE_BODY -> body(task.sessionId, task.responseBody)
        SearchScope.REQUEST_BODY -> body(task.sessionId, task.requestBody)
        SearchScope.QUERY -> UrlParts(task.url).queryItems.joinToString("\n") { "${it.first}: ${it.second}" }
        SearchScope.RESPONSE_HEADERS -> headers(task.response?.headers.orEmpty())
        SearchScope.REQUEST_HEADERS -> headers((task.currentRequest ?: task.originalRequest).headers)
        SearchScope.STREAM_EVENTS -> streamTranscript(streamEvents(task)).text
        SearchScope.URL, SearchScope.MESSAGE -> ""
    }

    private fun headers(headers: Map<String, String>): String =
        headers.entries.sortedBy { it.key.lowercase() }.joinToString("\n") { "${it.key}: ${it.value}" }

    private fun body(
        sessionId: String,
        body: BodyRecord?,
    ): String {
        val data = readBody(sessionId, body) ?: return ""
        val text = textOrNull(data) ?: return ""
        val isJson = body?.contentType.orEmpty().contains("json", ignoreCase = true)
        if (isJson && '\\' !in text && literal.isNotEmpty() && !text.contains(literal, ignoreCase = true)) return ""
        return formatBody(data, body?.contentType).text
    }

    private fun occurrences(
        scope: SearchScope,
        content: String,
    ): List<SearchOccurrence> {
        if (content.isEmpty()) return emptyList()
        var matchIndex = 0
        var lineNumber = 0
        val results = mutableListOf<SearchOccurrence>()
        for (line in content.lineSequence()) {
            lineNumber++
            val ranges = matcher.ranges(line, MATCH_LIMIT)
            if (ranges.isEmpty()) continue
            val range = ranges.first()
            val before = line.substring(0, range.first).trimStart()
            val length = if (scope == SearchScope.RESPONSE_BODY || scope == SearchScope.REQUEST_BODY) {
                PREFIX_LENGTH
            } else {
                EXTENDED_PREFIX_LENGTH
            }
            results += SearchOccurrence(
                scope = scope,
                line = lineNumber,
                column = range.first + 1,
                matchCount = ranges.size,
                prefix = if (before.length > length) "…" + before.takeLast(length) else before,
                match = line.substring(range.first, range.last + 1),
                suffix = line.substring(range.last + 1).take(SUFFIX_LENGTH),
                matchIndex = matchIndex,
            )
            matchIndex += ranges.size
            if (matchIndex >= MATCH_LIMIT) break
        }
        return results
    }
}
