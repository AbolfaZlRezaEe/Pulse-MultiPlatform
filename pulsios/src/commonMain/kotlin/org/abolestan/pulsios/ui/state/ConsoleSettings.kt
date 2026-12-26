package org.abolestan.pulsios.ui.state

import kotlinx.serialization.Serializable
import org.abolestan.pulsios.query.ConsoleFilters
import org.abolestan.pulsios.query.ConsoleMode
import org.abolestan.pulsios.query.GroupKey
import org.abolestan.pulsios.query.SortKey
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.search.SearchScope

@Serializable
internal data class ConsoleSettings(
    val mode: ConsoleMode = ConsoleMode.NETWORK,
    val sortKey: SortKey = SortKey.DATE,
    val isAscending: Boolean = false,
    val groupKey: GroupKey? = null,
    val searchScopes: Set<SearchScope> = DEFAULT_SCOPES,
    val searchOptions: StringOptions = StringOptions(),
    val recentSearches: List<RecentSearch> = emptyList(),
    val recentFilters: List<RecentFilters> = emptyList(),
    val isShowingCurrentRequest: Boolean = true,
    val shareOutput: ShareOutput = ShareOutput.ARCHIVE,
) {
    companion object {
        val DEFAULT_SCOPES = setOf(
            SearchScope.URL,
            SearchScope.RESPONSE_BODY,
            SearchScope.STREAM_EVENTS,
            SearchScope.MESSAGE,
        )
    }
}
