package org.abolestan.pulse.ui.state

import kotlinx.serialization.Serializable
import org.abolestan.pulse.query.ConsoleFilters
import org.abolestan.pulse.query.ConsoleMode
import org.abolestan.pulse.query.GroupKey
import org.abolestan.pulse.query.SortKey
import org.abolestan.pulse.query.filter.StringOptions
import org.abolestan.pulse.search.SearchScope

@Serializable
data class ConsoleSettings(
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
