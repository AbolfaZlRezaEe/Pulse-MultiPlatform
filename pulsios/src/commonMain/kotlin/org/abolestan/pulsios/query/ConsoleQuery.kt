package org.abolestan.pulsios.query

import org.abolestan.pulsios.query.filter.FilterEngine
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.store.InspectorSnapshot

internal class ConsoleQuery(
    private val snapshot: InspectorSnapshot,
    private val scope: ConsoleScope,
    private val sortKey: SortKey,
    private val isAscending: Boolean,
    private val groupKey: GroupKey?,
    private val isCountingOtherSessions: Boolean,
) {
    fun content(): ConsoleContent {
        val entries = sorted(matching(scope.sessions), sortKey, isAscending)
        return ConsoleContent(
            scope = scope,
            entries = entries,
            sections = groupKey?.let { grouped(entries, it, snapshot.sessions) },
            otherSessionsCount = if (isCountingOtherSessions && scope.sessions.isNotEmpty()) {
                matching(emptySet()).size - entries.size
            } else {
                0
            },
        )
    }

    private fun matching(sessions: Set<String>): List<InspectorEntry> {
        val engine = FilterEngine(scope.filters, sessions, scope.isOnlyErrors)
        val result = ArrayList<InspectorEntry>()
        if (scope.mode != ConsoleMode.LOGS) {
            snapshot.tasks.forEach { task ->
                InspectorEntry.Task(task).takeIf(engine::matches)?.let(result::add)
            }
        }
        if (scope.mode != ConsoleMode.NETWORK) {
            snapshot.messages.forEach { message ->
                InspectorEntry.Message(message).takeIf(engine::matches)?.let(result::add)
            }
        }
        return result
    }
}
