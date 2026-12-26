package org.abolestan.pulsios.ui.details

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.format.TextIndex
import org.abolestan.pulsios.format.TokenKind
import org.abolestan.pulsios.query.filter.MatchKind
import org.abolestan.pulsios.query.filter.MatchRule
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.query.filter.TextMatcher
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_case_sensitive
import org.abolestan.pulsios.resources.inspector_collapse
import org.abolestan.pulsios.resources.inspector_expand
import org.abolestan.pulsios.resources.inspector_kind
import org.abolestan.pulsios.resources.inspector_match_position
import org.abolestan.pulsios.resources.inspector_match_regex
import org.abolestan.pulsios.resources.inspector_match_text
import org.abolestan.pulsios.resources.inspector_match_wildcard
import org.abolestan.pulsios.resources.inspector_match_words
import org.abolestan.pulsios.resources.inspector_matching_rule
import org.abolestan.pulsios.resources.inspector_more
import org.abolestan.pulsios.resources.inspector_next_match
import org.abolestan.pulsios.resources.inspector_previous_match
import org.abolestan.pulsios.resources.inspector_rule_begins
import org.abolestan.pulsios.resources.inspector_rule_contains
import org.abolestan.pulsios.resources.inspector_rule_ends
import org.abolestan.pulsios.resources.inspector_rule_matches
import org.abolestan.pulsios.resources.inspector_rule_word
import org.abolestan.pulsios.ui.component.GlassButton
import org.abolestan.pulsios.ui.component.GlassGroup
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.SearchBar
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.motion.animatedItem
import org.abolestan.pulsios.ui.motion.controlSpec
import org.abolestan.pulsios.ui.theme.InspectorColors
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.monoStyle
import org.abolestan.pulsios.ui.theme.textStyle
import org.abolestan.pulsios.ui.theme.tokenColor
import org.jetbrains.compose.resources.stringResource

private const val ERROR_TAG = "error"
private const val MATCH_LIMIT = 2000
private const val MATCH_DEBOUNCE = 150L
private const val MATCH_OFFSET = -200
private val linkPattern = Regex("""https?://[^\s"'<>\\]+""")

private suspend fun matches(
    index: TextIndex,
    matcher: TextMatcher,
): List<TextMatch> {
    val result = mutableListOf<TextMatch>()
    for (line in 0 until index.lineCount) {
        currentCoroutineContext().ensureActive()
        matcher.ranges(index.line(line), MATCH_LIMIT - result.size).forEach { result += TextMatch(line, it) }
        if (result.size >= MATCH_LIMIT) break
    }
    return result
}

@Composable
internal fun TextViewer(
    content: StyledContent?,
    dispatcher: CoroutineDispatcher,
    initialSearch: String = "",
    initialMatch: Int = 0,
    initialOptions: StringOptions = StringOptions(),
    onErrorClick: () -> Unit = {},
) {
    val index by produceState<TextIndex?>(null, content) {
        value = content?.let { withContext(dispatcher) { TextIndex(it) } }
    }
    val colors = LocalInspectorColors.current
    val loaded = index
    if (loaded == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator(color = colors.secondary) }
    } else {
        IndexedTextViewer(
            index = loaded,
            dispatcher = dispatcher,
            initialSearch = initialSearch,
            initialMatch = initialMatch,
            initialOptions = initialOptions,
            onErrorClick = onErrorClick,
        )
    }
}

@Composable
private fun IndexedTextViewer(
    index: TextIndex,
    dispatcher: CoroutineDispatcher,
    initialSearch: String,
    initialMatch: Int,
    initialOptions: StringOptions,
    onErrorClick: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    var term by remember { mutableStateOf(initialSearch) }
    var options by remember { mutableStateOf(initialOptions) }
    var current by remember { mutableStateOf(initialMatch) }
    val matches by produceState(emptyList<TextMatch>(), index, term, options) {
        if (term.isEmpty()) {
            value = emptyList()
            return@produceState
        }
        delay(MATCH_DEBOUNCE)
        value = withContext(dispatcher) { matches(index, TextMatcher(term, options)) }
    }
    val matchesByLine = remember(matches) { matches.groupBy { it.line } }
    val focused = if (matches.isEmpty()) 0 else current.mod(matches.size)
    val focusedMatch = matches.getOrNull(focused)
    val listState = rememberLazyListState()
    var isFoldAnimated by remember(index) { mutableStateOf(false) }
    var collapsed by remember(index) { mutableStateOf(emptySet<Int>()) }
    val visible = remember(index, collapsed) { index.visibleLines(collapsed) }
    LaunchedEffect(focusedMatch) {
        val line = focusedMatch?.line ?: return@LaunchedEffect
        isFoldAnimated = false
        collapsed = collapsed.filterNot { line > it && line <= (index.regionEnd(it) ?: it) }.toSet()
        listState.scrollToItem(index.visibleLines(collapsed).indexOf(line), MATCH_OFFSET)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        SearchBar(
            value = term,
            onValueChange = {
                term = it
                current = 0
            },
            onSubmit = { current += 1 },
        )
        Box(modifier = Modifier.weight(1f)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = if (index.content.isFoldable) 0.dp else 16.dp,
                            top = 8.dp,
                            end = 16.dp,
                            bottom = 64.dp,
                        ),
                    ) {
                        items(
                            count = visible.size,
                            key = { visible[it] },
                            contentType = { index.regionEnd(visible[it]) != null },
                        ) { position ->
                            val line = visible[position]
                            TextRow(
                                index = index,
                                line = line,
                                matches = matchesByLine[line].orEmpty(),
                                focused = focusedMatch?.takeIf { it.line == line },
                                isCollapsed = line in collapsed,
                                modifier = animatedItem(isFoldAnimated),
                                onErrorClick = onErrorClick,
                                onToggle = {
                                    isFoldAnimated = true
                                    collapsed = if (line in collapsed) collapsed - line else collapsed + line
                                },
                            )
                        }
                    }
                }
            }
            if (term.isNotEmpty()) {
                SearchStepper(
                    position = if (matches.isEmpty()) 0 else focused + 1,
                    total = matches.size,
                    options = options,
                    onOptions = { options = it },
                    onStep = { current = if (matches.isEmpty()) 0 else (focused + it).mod(matches.size) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            bottom = 16.dp,
                        ),
                )
            }
        }
    }
}

@Composable
private fun TextRow(
    index: TextIndex,
    line: Int,
    matches: List<TextMatch>,
    focused: TextMatch?,
    isCollapsed: Boolean,
    onErrorClick: () -> Unit,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInspectorColors.current
    val end = index.regionEnd(line)
    val text = remember(index, line, matches, focused, colors) {
        annotated(
            index = index,
            line = line,
            matches = matches,
            focused = focused,
            colors = colors,
            onErrorClick = onErrorClick,
        )
    }
    val style = remember(colors) { monoStyle(size = 13, color = colors.primary) }
    Row(modifier = modifier) {
        if (end != null) {
            FoldToggle(
                isCollapsed = isCollapsed,
                onClick = onToggle,
            )
        } else if (index.content.isFoldable) {
            Spacer(Modifier.width(16.dp))
        }
        BasicText(
            text = if (isCollapsed && end != null) {
                folded(
                    text = text,
                    suffix = index.line(end).trim(),
                    colors = colors,
                    onExpand = onToggle,
                )
            } else {
                text
            },
            style = style,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun folded(
    text: AnnotatedString,
    suffix: String,
    colors: InspectorColors,
    onExpand: () -> Unit,
): AnnotatedString = buildAnnotatedString {
    append(text)
    val start = length
    append(" … ")
    addLink(
        LinkAnnotation.Clickable(
            tag = "fold",
            styles = TextLinkStyles(SpanStyle(color = colors.accent)),
            linkInteractionListener = { onExpand() },
        ),
        start,
        length,
    )
    append(suffix)
}

@Composable
private fun FoldToggle(
    isCollapsed: Boolean,
    onClick: () -> Unit,
) {
    val rotation by animateFloatAsState(if (isCollapsed) -90f else 0f, controlSpec())
    Box(
        modifier = Modifier
            .width(16.dp)
            .height(18.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Symbol(
            icon = InspectorIcons.chevronDown,
            modifier = Modifier.graphicsLayer { rotationZ = rotation },
            description = stringResource(
                if (isCollapsed) Res.string.inspector_expand else Res.string.inspector_collapse,
            ),
            tint = LocalInspectorColors.current.secondary,
            size = 10.dp,
        )
    }
}

private fun annotated(
    index: TextIndex,
    line: Int,
    matches: List<TextMatch>,
    focused: TextMatch?,
    colors: InspectorColors,
    onErrorClick: () -> Unit,
): AnnotatedString = buildAnnotatedString {
    val text = index.line(line)
    append(text)
    index.forEachSpan(line) { start, end, kind ->
        val style = when (kind) {
            TokenKind.HEADING -> SpanStyle(color = colors.secondary, fontWeight = FontWeight.SemiBold)
            TokenKind.ERROR -> {
                addLink(
                    LinkAnnotation.Clickable(
                        tag = ERROR_TAG,
                        linkInteractionListener = { onErrorClick() },
                    ),
                    start,
                    end,
                )
                SpanStyle(color = Color.White, background = colors.red)
            }
            TokenKind.KEY -> SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)
            else -> SpanStyle(color = tokenColor(kind, colors))
        }
        addStyle(style, start, end)
    }
    if ("://" in text) {
        linkPattern.findAll(text).forEach {
            addLink(
                LinkAnnotation.Url(it.value, TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))),
                it.range.first,
                it.range.last + 1,
            )
        }
    }
    matches.forEach { match ->
        addStyle(
            SpanStyle(
                color = if (match == focused) colors.onAccent else colors.primary,
                background = colors.accent.copy(alpha = if (match == focused) 0.8f else 0.3f),
            ),
            match.range.first,
            match.range.last + 1,
        )
    }
}

@Composable
private fun SearchStepper(
    position: Int,
    total: Int,
    options: StringOptions,
    onOptions: (StringOptions) -> Unit,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInspectorColors.current
    var isOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassGroup {
            GlassButton(InspectorIcons.chevronLeft, stringResource(Res.string.inspector_previous_match)) { onStep(-1) }
            Label(
                text = stringResource(Res.string.inspector_match_position, position, total),
                style = textStyle(size = 15, color = colors.primary).copy(fontFeatureSettings = "tnum"),
            )
            GlassButton(InspectorIcons.chevronRight, stringResource(Res.string.inspector_next_match)) { onStep(1) }
        }
        GlassGroup {
            GlassButton(InspectorIcons.more, stringResource(Res.string.inspector_more)) { isOpen = true }
            if (isOpen) PopupMenu(optionEntries(options, onOptions)) { isOpen = false }
        }
    }
}

@Composable
private fun optionEntries(
    options: StringOptions,
    onOptions: (StringOptions) -> Unit,
): List<MenuEntry> {
    val kinds = listOf(
        MatchKind.TEXT to stringResource(Res.string.inspector_match_text),
        MatchKind.WORDS to stringResource(Res.string.inspector_match_words),
        MatchKind.WILDCARD to stringResource(Res.string.inspector_match_wildcard),
        MatchKind.REGEX to stringResource(Res.string.inspector_match_regex),
    )
    val rules = listOf(
        MatchRule.CONTAINS to stringResource(Res.string.inspector_rule_contains),
        MatchRule.MATCHES to stringResource(Res.string.inspector_rule_matches),
        MatchRule.BEGINS to stringResource(Res.string.inspector_rule_begins),
        MatchRule.ENDS to stringResource(Res.string.inspector_rule_ends),
        MatchRule.WORD to stringResource(Res.string.inspector_rule_word),
    )
    return listOf<MenuEntry>(MenuEntry.Header(stringResource(Res.string.inspector_kind))) +
        kinds.map { (kind, title) ->
            MenuEntry.Action(title, isChecked = options.kind == kind) { onOptions(options.copy(kind = kind)) }
        } +
        MenuEntry.Divider +
        MenuEntry.Action(stringResource(Res.string.inspector_case_sensitive), isChecked = options.isCaseSensitive) {
            onOptions(options.copy(isCaseSensitive = !options.isCaseSensitive))
        } +
        MenuEntry.Divider +
        MenuEntry.Header(stringResource(Res.string.inspector_matching_rule)) +
        rules.map { (rule, title) ->
            MenuEntry.Action(title, isChecked = options.rule == rule) { onOptions(options.copy(rule = rule)) }
        }
}
