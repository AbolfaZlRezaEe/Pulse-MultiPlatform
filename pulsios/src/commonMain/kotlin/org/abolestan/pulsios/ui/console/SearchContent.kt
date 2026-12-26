package org.abolestan.pulsios.ui.console

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.query.filter.CustomField
import org.abolestan.pulsios.query.filter.CustomFilter
import org.abolestan.pulsios.query.filter.MatchRule
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_edit_filter
import org.abolestan.pulsios.resources.inspector_field_host
import org.abolestan.pulsios.resources.inspector_field_label
import org.abolestan.pulsios.resources.inspector_field_level
import org.abolestan.pulsios.resources.inspector_field_method
import org.abolestan.pulsios.resources.inspector_field_path
import org.abolestan.pulsios.resources.inspector_field_status_code
import org.abolestan.pulsios.resources.inspector_matches_count
import org.abolestan.pulsios.resources.inspector_occurrence_position
import org.abolestan.pulsios.search.SearchOccurrence
import org.abolestan.pulsios.search.SearchScope
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.ui.component.DashedPill
import org.abolestan.pulsios.ui.component.Disclosure
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.InspectorSheet
import org.abolestan.pulsios.ui.state.TextSource
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

private const val RECENT_PILLS = 3
private const val SUGGESTION_LIMIT = 3

internal fun filterSuggestions(
    snapshot: InspectorSnapshot,
    term: String,
): List<Pair<CustomField, String>> {
    if (term.isBlank()) return emptyList()
    val urls = snapshot.tasks.map { UrlParts(it.url) }
    val candidates = listOf(
        CustomField.LEVEL to LogLevel.entries.map { it.name.lowercase() },
        CustomField.LABEL to snapshot.messages.map { it.label },
        CustomField.HOST to urls.map { it.host },
        CustomField.METHOD to snapshot.tasks.map { it.method },
        CustomField.PATH to urls.map { it.path },
        CustomField.STATUS_CODE to snapshot.tasks.filter { it.response != null }.map { it.statusCode.toString() },
    ).filter { (field, _) ->
        snapshot.messages.isNotEmpty() || field != CustomField.LEVEL && field != CustomField.LABEL
    }
    return candidates
        .flatMap { (field, values) -> values.distinct().map { field to it } }
        .filter { (_, value) -> value.contains(term, ignoreCase = true) && term.length * 2 >= value.length }
        .sortedBy { it.second.length }
        .take(SUGGESTION_LIMIT)
}

internal fun applySuggestion(
    controller: InspectorController,
    suggestion: Pair<CustomField, String>,
): CustomFilter {
    val filter = CustomFilter(
        id = controller.store.newId(),
        field = suggestion.first,
        value = suggestion.second,
        options = StringOptions(rule = MatchRule.MATCHES),
    )
    controller.filters = controller.filters.copy(customFilters = controller.filters.customFilters + filter)
    controller.searchTerm = ""
    return filter
}

@Composable
internal fun SearchSuggestions(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
) {
    val colors = LocalInspectorColors.current
    val recent = controller.settings.recentSearches
    if (controller.searchTerm.isEmpty() && recent.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            recent.take(RECENT_PILLS).forEach { search ->
                DashedPill(
                    text = search.term,
                    onClick = {
                        controller.updateSettings { it.copy(searchOptions = search.options) }
                        controller.searchTerm = search.term
                    },
                )
            }
            DashedPill(
                text = "…",
                onClick = { controller.sheet = InspectorSheet.RECENT_SEARCHES },
            )
        }
    }
    val suggestions by produceState(emptyList(), snapshot, controller.searchTerm) {
        val term = controller.searchTerm
        value = withContext(controller.computeDispatcher) { filterSuggestions(snapshot, term) }
    }
    suggestions.forEach { suggestion ->
        val (field, value) = suggestion
        val icon = when (field) {
            CustomField.LEVEL -> InspectorIcons.flag
            CustomField.LABEL -> InspectorIcons.tag
            CustomField.HOST -> InspectorIcons.server
            CustomField.METHOD -> InspectorIcons.method
            CustomField.STATUS_CODE -> InspectorIcons.number
            else -> InspectorIcons.path
        }
        val name = stringResource(
            when (field) {
                CustomField.LEVEL -> Res.string.inspector_field_level
                CustomField.LABEL -> Res.string.inspector_field_label
                CustomField.HOST -> Res.string.inspector_field_host
                CustomField.METHOD -> Res.string.inspector_field_method
                CustomField.STATUS_CODE -> Res.string.inspector_field_status_code
                else -> Res.string.inspector_field_path
            },
        )
        val start = value.indexOf(controller.searchTerm, ignoreCase = true).coerceAtLeast(0)
        val text = buildAnnotatedString {
            withStyle(SpanStyle(color = colors.secondary)) { append("$name $value") }
            val offset = name.length + 1 + start
            addStyle(
                SpanStyle(color = colors.primary),
                offset,
                minOf(offset + controller.searchTerm.length, name.length + 1 + value.length),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { applySuggestion(controller, suggestion) }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Symbol(icon, colors.secondary, 18.dp)
            BasicText(
                text = text,
                style = textStyle(size = 16, color = colors.primary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            val edit = stringResource(Res.string.inspector_edit_filter)
            Box(
                modifier = Modifier.clickable {
                    controller.editedFilter = applySuggestion(controller, suggestion)
                },
            ) {
                Symbol(
                    icon = InspectorIcons.more,
                    tint = colors.accent,
                    size = 18.dp,
                    description = edit,
                )
            }
        }
    }
}

@Composable
internal fun OccurrenceRow(
    controller: InspectorController,
    taskId: String,
    occurrence: SearchOccurrence,
) {
    val colors = LocalInspectorColors.current
    val source = when (occurrence.scope) {
        SearchScope.RESPONSE_BODY -> TextSource.RESPONSE_BODY
        SearchScope.REQUEST_BODY -> TextSource.REQUEST_BODY
        SearchScope.RESPONSE_HEADERS -> TextSource.RESPONSE_HEADERS
        SearchScope.REQUEST_HEADERS -> TextSource.REQUEST_HEADERS
        SearchScope.STREAM_EVENTS -> TextSource.STREAM_EVENTS
        else -> TextSource.REQUEST_DETAILS
    }
    val position = stringResource(
        Res.string.inspector_occurrence_position,
        occurrence.scope.title,
        occurrence.line,
        occurrence.column,
    )
    val count = stringResource(Res.string.inspector_matches_count, occurrence.matchCount)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                controller.rememberSearch()
                controller.open(
                    InspectorRoute.Text(
                        taskId = taskId,
                        source = source,
                        searchTerm = controller.searchTerm,
                        matchIndex = occurrence.matchIndex,
                    ),
                )
            }
            .padding(
                start = 20.dp,
                end = 12.dp,
                top = 6.dp,
                bottom = 6.dp,
            )
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .background(colors.gray4),
        )
        Column(modifier = Modifier.weight(1f)) {
            Label(
                text = if (occurrence.matchCount > 1) "$position · $count" else position,
                style = textStyle(size = 12, color = colors.secondary),
                maxLines = 1,
            )
            val preview = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.secondary)) { append(occurrence.prefix) }
                withStyle(SpanStyle(color = colors.primary)) { append(occurrence.match) }
                withStyle(SpanStyle(color = colors.secondary)) { append(occurrence.suffix) }
            }
            BasicText(
                text = preview,
                style = textStyle(size = 13, color = colors.primary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Disclosure()
    }
}
