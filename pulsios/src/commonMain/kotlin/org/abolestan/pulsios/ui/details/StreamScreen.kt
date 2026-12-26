package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.export.streamAttributes
import org.abolestan.pulsios.export.streamEventHeader
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatTimestamp
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.stream.StreamDirection
import org.abolestan.pulsios.model.stream.StreamEventKind
import org.abolestan.pulsios.model.stream.StreamEventRecord
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.query.filter.TextMatcher
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_all
import org.abolestan.pulsios.resources.inspector_copy
import org.abolestan.pulsios.resources.inspector_event_kinds
import org.abolestan.pulsios.resources.inspector_events_as_text
import org.abolestan.pulsios.resources.inspector_events_dropped
import org.abolestan.pulsios.resources.inspector_events_empty
import org.abolestan.pulsios.resources.inspector_events_removed
import org.abolestan.pulsios.resources.inspector_more
import org.abolestan.pulsios.resources.inspector_received
import org.abolestan.pulsios.resources.inspector_sent
import org.abolestan.pulsios.resources.inspector_share
import org.abolestan.pulsios.ui.component.Disclosure
import org.abolestan.pulsios.ui.component.GlassButton
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.component.NavigationBar
import org.abolestan.pulsios.ui.component.Placeholder
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.SearchBar
import org.abolestan.pulsios.ui.component.Segmented
import org.abolestan.pulsios.ui.component.Separator
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.console.CellContainer
import org.abolestan.pulsios.ui.console.shareEntries
import org.abolestan.pulsios.ui.motion.ListMotion
import org.abolestan.pulsios.ui.motion.animatedItem
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.TextSource
import org.abolestan.pulsios.ui.theme.InspectorColors
import org.abolestan.pulsios.ui.theme.InspectorIcon
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.monoStyle
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

internal const val STREAM_LIST_TAG = "inspectorStreamList"

private const val PREVIEW_LENGTH = 1_000
private const val PREVIEW_LINES = 4
private val directions = listOf(null, StreamDirection.RECEIVED, StreamDirection.SENT)

internal fun streamColor(
    event: StreamEventRecord,
    colors: InspectorColors,
) = when {
    event.kind == StreamEventKind.ERROR || event.kind == StreamEventKind.CONNECT_ERROR -> colors.red
    event.direction == StreamDirection.SENT -> colors.accent
    event.direction == StreamDirection.RECEIVED -> colors.indigo
    else -> colors.secondary
}

internal fun streamIcon(event: StreamEventRecord): InspectorIcon = when {
    event.kind == StreamEventKind.ERROR || event.kind == StreamEventKind.CONNECT_ERROR ->
        InspectorIcons.errorOctagonFill
    event.direction == StreamDirection.SENT -> InspectorIcons.arrowUpCircleFill
    event.direction == StreamDirection.RECEIVED -> InspectorIcons.arrowDownCircleFill
    else -> InspectorIcons.dot
}

private fun filtered(
    events: List<StreamEventRecord>,
    term: String,
    direction: StreamDirection?,
    hiddenKinds: Set<StreamEventKind>,
): List<StreamEventRecord> {
    if (term.isEmpty() && direction == null && hiddenKinds.isEmpty()) return events
    val matcher = term.takeIf { it.isNotEmpty() }?.let { TextMatcher(it, StringOptions()) }
    return events.filter { event ->
        (direction == null || event.direction == direction) && event.kind !in hiddenKinds &&
            (matcher == null || matcher.matches(event.text) || matcher.matches(streamEventHeader(event)))
    }
}

@Composable
internal fun StreamScreen(
    controller: InspectorController,
    task: NetworkTaskRecord,
) {
    val colors = LocalInspectorColors.current
    val currentTask by rememberUpdatedState(task)
    var term by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf<StreamDirection?>(null) }
    var hiddenKinds by remember { mutableStateOf(emptySet<StreamEventKind>()) }
    val events by produceState<List<StreamEventRecord>?>(null, task.id) {
        snapshotFlow { currentTask }
            .distinctUntilChanged { old, new -> old.stream == new.stream }
            .conflate()
            .collect { value = withContext(controller.computeDispatcher) { controller.store.streamEvents(it) } }
    }
    val shown by produceState<List<StreamEventRecord>?>(null, term, direction, hiddenKinds) {
        snapshotFlow { events }
            .conflate()
            .collect { loaded ->
                value = loaded?.let {
                    withContext(controller.computeDispatcher) { filtered(it, term, direction, hiddenKinds) }
                }
            }
    }
    val listMotion = remember { ListMotion() }
    val isAnimated = remember(shown) {
        shown?.let { listMotion.update(it.size, Triple(term, direction, hiddenKinds)) }
        listMotion.isAnimated
    }
    val listState = rememberLazyListState()
    var isFollowing by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to listState.canScrollForward }
            .collect { (isScrolling, canScroll) -> if (isScrolling) isFollowing = !canScroll }
    }
    LaunchedEffect(shown?.size) {
        val size = shown?.size ?: 0
        if (isFollowing && size > 0) listState.scrollToItem(size)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        StreamNavigationBar(
            controller = controller,
            task = task,
            kinds = remember(events) { events.orEmpty().map { it.kind }.distinct().sorted() },
            hiddenKinds = hiddenKinds,
            onHiddenKinds = { hiddenKinds = it },
        )
        SearchBar(
            value = term,
            onValueChange = { term = it },
            isActive = term.isNotEmpty(),
            onClose = { term = "" },
        )
        Segmented(
            options = listOf(
                stringResource(Res.string.inspector_all),
                stringResource(Res.string.inspector_received),
                stringResource(Res.string.inspector_sent),
            ),
            selected = directions.indexOf(direction),
            onSelect = { direction = directions[it] },
            modifier = Modifier.padding(
                start = 14.dp,
                end = 14.dp,
                bottom = 4.dp,
            ),
            isExpanded = true,
        )
        Box(modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(STREAM_LIST_TAG),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                val dropped = task.stream?.droppedCount ?: 0
                item(key = "header") {
                    if (dropped > 0) StreamNote(stringResource(Res.string.inspector_events_dropped, dropped))
                }
                val visible = shown
                if (visible?.isEmpty() == true) {
                    item(key = "empty") {
                        Placeholder(
                            icon = InspectorIcons.noSign,
                            title = stringResource(Res.string.inspector_events_empty),
                            subtitle = if (task.stream?.isRemoved == true) {
                                stringResource(Res.string.inspector_events_removed)
                            } else {
                                null
                            },
                        )
                    }
                }
                items(
                    items = visible.orEmpty(),
                    key = { it.index },
                ) { event ->
                    StreamRow(
                        controller = controller,
                        task = task,
                        event = event,
                        modifier = animatedItem(isAnimated),
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamNavigationBar(
    controller: InspectorController,
    task: NetworkTaskRecord,
    kinds: List<StreamEventKind>,
    hiddenKinds: Set<StreamEventKind>,
    onHiddenKinds: (Set<StreamEventKind>) -> Unit,
) {
    var isShareOpen by remember { mutableStateOf(false) }
    var isMoreOpen by remember { mutableStateOf(false) }
    NavigationBar(
        title = task.stream?.protocol?.title.orEmpty(),
        onBack = { controller.backButtonClicked() },
    ) {
        Box {
            GlassButton(
                icon = InspectorIcons.share,
                description = stringResource(Res.string.inspector_share),
                iconSize = 22.dp,
            ) { isShareOpen = true }
            if (isShareOpen) {
                val share = shareEntries(
                    controller = controller,
                    entries = { listOf(InspectorEntry.Task(task)) },
                    isCurlIncluded = false,
                )
                PopupMenu(share) { isShareOpen = false }
            }
        }
        Box {
            GlassButton(
                icon = InspectorIcons.more,
                description = stringResource(Res.string.inspector_more),
                iconSize = 22.dp,
            ) { isMoreOpen = true }
            if (isMoreOpen) {
                val asText = MenuEntry.Action(
                    title = stringResource(Res.string.inspector_events_as_text),
                    icon = InspectorIcons.textJustify,
                ) { controller.open(InspectorRoute.Text(task.id, TextSource.STREAM_EVENTS)) }
                val header = MenuEntry.Header(stringResource(Res.string.inspector_event_kinds))
                val toggles = kinds.map { kind ->
                    MenuEntry.Action(
                        title = kind.title,
                        isChecked = kind !in hiddenKinds,
                    ) { onHiddenKinds(if (kind in hiddenKinds) hiddenKinds - kind else hiddenKinds + kind) }
                }
                PopupMenu(listOf(asText, MenuEntry.Divider, header) + toggles) { isMoreOpen = false }
            }
        }
    }
}

@Composable
private fun StreamNote(text: String) {
    val colors = LocalInspectorColors.current
    Label(
        text = text,
        style = textStyle(size = 13, color = colors.secondary),
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
    )
}

@Composable
private fun StreamRow(
    controller: InspectorController,
    task: NetworkTaskRecord,
    event: StreamEventRecord,
    modifier: Modifier = Modifier,
) {
    val copy = stringResource(Res.string.inspector_copy)
    CellContainer(
        modifier = modifier,
        onClick = { controller.open(InspectorRoute.StreamEvent(task.id, event)) },
        menu = {
            listOf(
                MenuEntry.Action(copy, InspectorIcons.copy) {
                    controller.platform.copyText(event.text.ifEmpty { event.binary ?: event.title })
                },
            )
        },
    ) {
        Column {
            StreamCell(event)
            Separator(Modifier.padding(start = 20.dp, end = 8.dp))
        }
    }
}

@Composable
private fun StreamCell(event: StreamEventRecord) {
    val colors = LocalInspectorColors.current
    val color = streamColor(event, colors)
    val info = remember(event, colors) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = if (color == colors.red) color else colors.primary, fontWeight = FontWeight.Medium)) {
                append(event.title)
            }
            val details = listOfNotNull(
                event.kind.title.takeIf { event.name.isNotEmpty() },
                streamAttributes(event).ifEmpty { null },
                formatBytes(event.size).takeIf { event.size > 0 },
            )
            details.forEach { append(" · $it") }
        }
    }
    val preview = remember(event) {
        (event.text.ifEmpty { event.binary.orEmpty() }).take(PREVIEW_LENGTH).trim()
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 34.dp,
                top = 10.dp,
                bottom = 10.dp,
                end = 12.dp,
            ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(end = 10.dp),
            ) {
                BasicText(
                    text = info,
                    modifier = Modifier.weight(1f),
                    style = textStyle(size = 13, color = colors.secondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Label(
                    text = remember(event) { formatTimestamp(event.createdAt) },
                    style = textStyle(size = 12, color = colors.secondary).copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                )
            }
            if (preview.isNotEmpty()) {
                Label(
                    text = preview,
                    style = monoStyle(size = 13, color = colors.primary),
                    maxLines = PREVIEW_LINES,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
        }
        Symbol(
            icon = streamIcon(event),
            tint = color,
            size = 14.dp,
            modifier = Modifier.offset(x = (-22).dp, y = 1.dp),
        )
        Disclosure(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 6.dp, y = 3.dp),
        )
    }
}
