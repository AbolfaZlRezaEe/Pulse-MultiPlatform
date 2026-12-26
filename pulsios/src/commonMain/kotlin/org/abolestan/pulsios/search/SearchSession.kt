package org.abolestan.pulsios.search

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.abolestan.pulsios.model.InspectorEntry

internal class SearchSession(
    private val engine: SearchEngine,
    entries: List<InspectorEntry>,
) {
    private val searchedIds = entries.mapTo(HashSet()) { it.id }
    private val searched = HashMap<String, Pair<InspectorEntry, SearchResult?>>()

    suspend fun search(entries: List<InspectorEntry>): SearchOutput {
        val rows = ArrayList<SearchRow>()
        var resultCount = 0
        var newResultCount = 0
        entries.forEach { entry ->
            currentCoroutineContext().ensureActive()
            val result = result(entry) ?: return@forEach
            if (entry.id !in searchedIds) {
                newResultCount++
                return@forEach
            }
            resultCount++
            rows += SearchRow.Entry(entry, result.urlRanges, result.occurrences.isEmpty())
            result.occurrences.forEachIndexed { index, occurrence ->
                rows += SearchRow.Occurrence(entry.id, occurrence, index == result.occurrences.lastIndex)
            }
        }
        return SearchOutput(rows, resultCount, newResultCount)
    }

    private fun result(entry: InspectorEntry): SearchResult? {
        val known = searched[entry.id]
        if (known != null && known.first == entry) return known.second
        return engine.search(entry).also { searched[entry.id] = entry to it }
    }
}
