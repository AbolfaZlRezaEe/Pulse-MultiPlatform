package org.abolestan.pulsios.ui.console

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.query.ConsoleContent
import org.abolestan.pulsios.query.ConsoleMode
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_all
import org.abolestan.pulsios.resources.inspector_empty
import org.abolestan.pulsios.resources.inspector_logs
import org.abolestan.pulsios.resources.inspector_network
import org.abolestan.pulsios.resources.inspector_share
import org.abolestan.pulsios.resources.inspector_show_new_results
import org.abolestan.pulsios.search.SearchOutput
import org.abolestan.pulsios.search.SearchSession
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.ui.component.GlassButton
import org.abolestan.pulsios.ui.component.GlassGroup
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.SearchBar
import org.abolestan.pulsios.ui.link.ViewerBanner
import org.abolestan.pulsios.ui.component.Segmented
import org.abolestan.pulsios.ui.motion.ListMotion
import org.abolestan.pulsios.ui.motion.animatedItem
import org.abolestan.pulsios.ui.motion.controlSpec
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

internal const val CONSOLE_LIST_TAG = "inspectorConsoleList"

private const val SEARCH_DEBOUNCE = 200L

@Composable
internal fun ConsoleScreen(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
    searchFocus: FocusRequester,
    onClose: (() -> Unit)?,
) {
    val colors = LocalInspectorColors.current
    val focusManager = LocalFocusManager.current
    val currentSnapshot by rememberUpdatedState(snapshot)
    val content by produceState<ConsoleContent?>(null, controller) {
        snapshotFlow { controller.query(currentSnapshot) }
            .conflate()
            .collect { query -> value = withContext(controller.computeDispatcher) { query.content() } }
    }
    val entries = content?.entries.orEmpty()
    val listMotion = remember { ListMotion() }
    val collapsed = controller.collapsedSections
    val isAnimated = remember(content, collapsed) {
        content?.let { listMotion.update(it.entries.size, it.scope to collapsed) }
        listMotion.isAnimated
    }
    val barSpec = controlSpec<Float>()
    val selectionProgress = animateFloatAsState(if (controller.isSelecting) 1f else 0f, controlSpec())
    val sectionIds = content?.sectionIds.orEmpty()
    val term = controller.searchTerm
    var refreshCount by remember { mutableStateOf(0) }
    val results by produceState<SearchOutput?>(
        null,
        term,
        controller.settings.searchScopes,
        controller.settings.searchOptions,
        content?.scope,
        refreshCount,
    ) {
        if (term.isEmpty()) {
            value = null
            return@produceState
        }
        delay(SEARCH_DEBOUNCE)
        val session = SearchSession(controller.searchEngine(), entries)
        snapshotFlow { content?.entries.orEmpty() }
            .conflate()
            .collect { searched -> value = withContext(controller.computeDispatcher) { session.search(searched) } }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground),
    ) {
        ConsoleNavigationBar(
            controller = controller,
            snapshot = snapshot,
            entries = entries,
            sectionIds = sectionIds,
            resultCount = results?.resultCount,
            onClose = onClose,
        )
        SearchBar(
            value = term,
            onValueChange = {
                controller.searchTerm = it
                controller.isSearching = true
            },
            focusRequester = searchFocus,
            isActive = controller.isSearching,
            onFocused = { controller.isSearching = true },
            onSubmit = controller::rememberSearch,
            onClose = {
                focusManager.clearFocus()
                controller.searchClosed()
            },
        )
        controller.viewerLink?.let { ViewerBanner(controller, it) }
        val modes = listOf(
            ConsoleMode.ALL,
            ConsoleMode.NETWORK,
            ConsoleMode.LOGS,
        )
        Segmented(
            options = listOf(
                stringResource(Res.string.inspector_all),
                stringResource(Res.string.inspector_network),
                stringResource(Res.string.inspector_logs),
            ),
            selected = modes.indexOf(controller.settings.mode),
            onSelect = { controller.modeSelected(modes[it]) },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            isExpanded = true,
        )
        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(CONSOLE_LIST_TAG),
                contentPadding = PaddingValues(bottom = if (controller.isSelecting) 80.dp else 16.dp),
            ) {
                item(key = "toolbar") { ConsoleToolbar(controller, sectionIds) }
                if (controller.isSearching) {
                    item(key = "suggestions") {
                        Column { SearchSuggestions(controller, snapshot) }
                    }
                }
                val found = results
                val sections = content?.sections
                when {
                    term.isNotEmpty() && found != null -> {
                        if (found.newResultCount > 0) {
                            item(key = "newResults") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { refreshCount++ }
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Label(
                                        text = stringResource(
                                            Res.string.inspector_show_new_results,
                                            found.newResultCount.toString(),
                                        ),
                                        style = textStyle(
                                            size = 15,
                                            color = colors.accent,
                                            weight = FontWeight.Medium,
                                        ),
                                    )
                                }
                            }
                        }
                        items(
                            items = found.rows,
                            key = { it.key },
                            contentType = { it::class },
                        ) { SearchResultRow(controller, it) }
                        item(key = "searchFooter") {
                            SearchFooter(controller, found.resultCount == 0, content?.otherSessionsCount ?: 0)
                        }
                    }
                    content == null -> Unit
                    entries.isEmpty() -> item(key = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Label(
                                text = stringResource(Res.string.inspector_empty),
                                style = textStyle(size = 15, color = colors.secondary),
                            )
                        }
                    }
                    sections == null -> items(
                        items = entries,
                        key = { it.id },
                        contentType = { it::class },
                    ) {
                        EntryRow(
                            controller = controller,
                            entry = it,
                            selectionProgress = selectionProgress,
                            modifier = animatedItem(isAnimated),
                        )
                    }
                    else -> sections.forEach { section ->
                        item(key = "section:" + section.id) {
                            SectionHeader(
                                controller = controller,
                                section = section,
                                modifier = animatedItem(isAnimated),
                            )
                        }
                        if (section.id !in collapsed) {
                            items(
                                items = section.entries,
                                key = { section.id + it.id },
                                contentType = { it::class },
                            ) {
                                EntryRow(
                                    controller = controller,
                                    entry = it,
                                    selectionProgress = selectionProgress,
                                    modifier = animatedItem(isAnimated),
                                )
                            }
                        }
                    }
                }
            }
            AnimatedContent(
                targetState = controller.isSelecting,
                modifier = Modifier.align(Alignment.BottomStart),
                transitionSpec = { fadeIn(barSpec) togetherWith fadeOut(barSpec) },
            ) { isSelecting ->
                if (isSelecting) SelectionBar(controller, entries)
            }
        }
    }
}

@Composable
private fun SelectionBar(
    controller: InspectorController,
    entries: List<InspectorEntry>,
) {
    var isOpen by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        GlassGroup {
            GlassButton(
                icon = InspectorIcons.share,
                description = stringResource(Res.string.inspector_share),
                iconSize = 22.dp,
                onClick = { isOpen = controller.selection.isNotEmpty() },
            )
            if (isOpen) {
                val share = shareEntries(
                    controller = controller,
                    entries = { entries.filter { it.id in controller.selection } },
                    isCurlIncluded = true,
                )
                PopupMenu(share) { isOpen = false }
            }
        }
    }
}
