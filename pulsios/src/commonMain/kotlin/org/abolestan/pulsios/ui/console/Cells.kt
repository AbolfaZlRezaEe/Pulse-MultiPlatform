package org.abolestan.pulsios.ui.console

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.display.ContentSettings
import org.abolestan.pulsios.display.FooterSettings
import org.abolestan.pulsios.display.HeaderSettings
import org.abolestan.pulsios.display.TaskFormatter
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatTimestamp
import org.abolestan.pulsios.format.statusDescription
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.stream.StreamProtocol
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.model.TaskType
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_events_count
import org.abolestan.pulsios.resources.inspector_status_closed
import org.abolestan.pulsios.resources.inspector_status_connected
import org.abolestan.pulsios.resources.inspector_status_downloading
import org.abolestan.pulsios.resources.inspector_status_error
import org.abolestan.pulsios.resources.inspector_status_pending
import org.abolestan.pulsios.resources.inspector_status_streaming
import org.abolestan.pulsios.resources.inspector_status_uploading
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.Separator
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.state.LocalInspectorDelegate
import org.abolestan.pulsios.ui.theme.InspectorColors
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.monoStyle
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

private const val DEFAULT_LABEL = "default"
private const val MESSAGE_PREVIEW_LENGTH = 4_000

internal fun stateColor(
    state: TaskState,
    colors: InspectorColors,
): Color = when (state) {
    TaskState.PENDING -> colors.orange
    TaskState.SUCCESS -> colors.green
    TaskState.FAILURE -> colors.red
}

internal fun levelColor(
    level: LogLevel,
    colors: InspectorColors,
): Color = when (level) {
    LogLevel.TRACE -> colors.secondary
    LogLevel.DEBUG, LogLevel.INFO -> colors.primary
    LogLevel.NOTICE, LogLevel.WARNING -> colors.orange
    LogLevel.ERROR, LogLevel.CRITICAL -> colors.red
}

@Composable
internal fun statusTitle(task: NetworkTaskRecord): String = when (task.state) {
    TaskState.PENDING -> {
        val title = stringResource(
            when (task.taskType) {
                TaskType.UPLOAD -> Res.string.inspector_status_uploading
                TaskType.DOWNLOAD -> Res.string.inspector_status_downloading
                else -> when (task.stream?.protocol) {
                    null -> Res.string.inspector_status_pending
                    StreamProtocol.SERVER_SENT_EVENTS -> Res.string.inspector_status_streaming
                    else -> Res.string.inspector_status_connected
                }
            },
        )
        if (task.completedUnitCount > 0 && task.totalUnitCount > 0) {
            "$title ${formatBytes(task.completedUnitCount)} / ${formatBytes(task.totalUnitCount)}"
        } else {
            title
        }
    }
    else -> when {
        task.response != null && task.error == null -> statusDescription(task.statusCode)
        task.stream != null && task.error == null && task.state == TaskState.SUCCESS ->
            stringResource(Res.string.inspector_status_closed)
        else -> task.error?.shortDescription?.takeIf { it.isNotEmpty() }
            ?: stringResource(Res.string.inspector_status_error)
    }
}

internal fun entryColor(
    entry: InspectorEntry,
    colors: InspectorColors,
): Color = when (entry) {
    is InspectorEntry.Task -> stateColor(entry.task.state, colors)
    is InspectorEntry.Message -> if (entry.message.level >= LogLevel.NOTICE) {
        levelColor(entry.message.level, colors)
    } else {
        colors.gray3
    }
}

internal fun Modifier.cardShape(): Modifier = padding(horizontal = 14.dp, vertical = 3.dp)
    .clip(RoundedCornerShape(10.dp))

internal fun Modifier.statusStripe(color: Color): Modifier = drawWithContent {
    drawContent()
    drawRect(color = color, size = Size(4.dp.toPx(), size.height))
}

@Composable
internal fun MethodTag(method: String) {
    val colors = LocalInspectorColors.current
    Label(
        text = method,
        style = textStyle(
            size = 10,
            color = colors.accent,
            weight = FontWeight.Bold,
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(colors.accentSoft)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        maxLines = 1,
    )
}

internal fun highlighted(
    text: String,
    ranges: List<IntRange>,
    base: Color,
    match: Color,
): AnnotatedString = buildAnnotatedString {
    if (ranges.isEmpty()) {
        withStyle(SpanStyle(color = match)) { append(text) }
        return@buildAnnotatedString
    }
    withStyle(SpanStyle(color = base)) { append(text) }
    ranges.forEach {
        if (it.first < text.length) {
            addStyle(SpanStyle(color = match), it.first, minOf(it.last + 1, text.length))
        }
    }
}

@Composable
internal fun CellContainer(
    onClick: () -> Unit,
    menu: @Composable () -> List<MenuEntry>,
    modifier: Modifier = Modifier,
    onSwipeShare: (() -> Unit)? = null,
    stripe: Color? = null,
    content: @Composable () -> Unit,
) {
    if (onSwipeShare == null) {
        CellBody(
            onClick = onClick,
            menu = menu,
            modifier = modifier,
            stripe = stripe,
            content = content,
        )
    } else {
        SwipeToShare(onSwipeShare, modifier) {
            CellBody(
                onClick = onClick,
                menu = menu,
                stripe = stripe,
                content = content,
            )
        }
    }
}

@Composable
private fun CellBody(
    onClick: () -> Unit,
    menu: @Composable () -> List<MenuEntry>,
    modifier: Modifier = Modifier,
    stripe: Color? = null,
    content: @Composable () -> Unit,
) {
    val colors = LocalInspectorColors.current
    var isMenuOpen by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(if (stripe == null) colors.background else colors.card)
            .then(if (stripe == null) Modifier else Modifier.statusStripe(stripe))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) isMenuOpen = true
                    }
                }
            }
            .combinedClickable(onClick = onClick, onLongClick = { isMenuOpen = true }),
    ) {
        content()
        if (isMenuOpen) PopupMenu(menu()) { isMenuOpen = false }
    }
}

@Composable
private fun CellHeader(
    info: AnnotatedString,
    createdAt: Long,
    isPinned: Boolean,
    settings: HeaderSettings,
) {
    val colors = LocalInspectorColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        BasicText(
            text = info,
            modifier = Modifier.weight(1f),
            style = textStyle(size = settings.fontSize, color = colors.secondary),
            maxLines = settings.lineLimit,
            overflow = TextOverflow.Ellipsis,
        )
        if (isPinned) Symbol(InspectorIcons.bookmark, colors.pink, 10.dp)
        Label(
            text = remember(createdAt) { formatTimestamp(createdAt) },
            style = textStyle(size = 12, color = colors.secondary).copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
        )
    }
}

private fun cellStyle(
    size: Int,
    color: Color,
    isMonospaced: Boolean,
): TextStyle = if (isMonospaced) monoStyle(size = size - 1, color = color) else textStyle(size = size, color = color)

@Composable
internal fun TaskCell(
    task: NetworkTaskRecord,
    urlRanges: List<IntRange>? = null,
) {
    val colors = LocalInspectorColors.current
    val delegate = LocalInspectorDelegate.current
    val settings = remember(task, delegate) { delegate.displaySettings(task) }
    val formatter = remember(task, delegate) { TaskFormatter(task, delegate) }
    val title = if (task.state != TaskState.PENDING && task.response != null && task.error == null) {
        task.statusCode.toString()
    } else {
        statusTitle(task)
    }
    val events = task.stream?.let { stream ->
        listOf(stream.protocol.title, stringResource(Res.string.inspector_events_count, stream.eventCount))
    }.orEmpty()
    val info = remember(formatter, settings, title, events, colors) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = stateColor(task.state, colors),
                    fontWeight = FontWeight.Bold,
                ),
            ) { append(title) }
            events.forEach { append(" · $it") }
            val details = formatter.joined(settings.header.fields)
            if (details.isNotEmpty()) append("  $details")
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                top = 8.dp,
                bottom = 8.dp,
                end = 12.dp,
            ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            CellHeader(
                info = info,
                createdAt = task.createdAt,
                isPinned = task.isPinned,
                settings = settings.header,
            )
            val custom = remember(task, delegate) { delegate.contentView(task) }
            if (custom == null || urlRanges != null) {
                TaskContent(
                    task = task,
                    settings = settings.content,
                    formatter = formatter,
                    urlRanges = urlRanges,
                )
            } else {
                custom()
            }
            if (urlRanges == null) TaskFooter(settings.footer, formatter)
        }
    }
}

@Composable
private fun TaskContent(
    task: NetworkTaskRecord,
    settings: ContentSettings,
    formatter: TaskFormatter,
    urlRanges: List<IntRange>?,
) {
    val colors = LocalInspectorColors.current
    val text = remember(formatter, settings, urlRanges, colors) {
        buildAnnotatedString {
            if (urlRanges == null) {
                append(formatter.content(settings) ?: "–")
            } else {
                append(highlighted(task.url, urlRanges, colors.secondary, colors.primary))
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (settings.isMethodShown) {
            Box(modifier = Modifier.padding(top = 2.dp)) { MethodTag(task.method) }
        }
        BasicText(
            text = text,
            style = cellStyle(
                size = settings.fontSize,
                color = colors.primary,
                isMonospaced = settings.isMonospaced,
            ).copy(fontWeight = FontWeight.SemiBold),
            maxLines = settings.lineLimit,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TaskFooter(
    settings: FooterSettings,
    formatter: TaskFormatter,
) {
    val style = cellStyle(
        size = settings.fontSize,
        color = LocalInspectorColors.current.secondary,
        isMonospaced = settings.isMonospaced,
    )
    val fields = remember(formatter, settings) { formatter.joined(settings.fields) }
    if (fields.isNotEmpty()) {
        Label(
            text = fields,
            style = style,
            maxLines = settings.lineLimit,
        )
    }
    val additional = settings.additionalFields.mapNotNull { field ->
        formatter.value(field)?.let { fieldTitle(field) to it }
    }
    if (additional.isEmpty()) return
    Separator(Modifier.padding(vertical = 2.dp))
    additional.forEach { (title, value) ->
        BasicText(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append("$title: ") }
                append(value)
            },
            style = style,
            maxLines = settings.lineLimit,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun MessageCell(message: LogMessageRecord) {
    val colors = LocalInspectorColors.current
    val settings = LocalInspectorDelegate.current.displaySettings
    val color = levelColor(message.level, colors)
    val info = remember(message, colors) {
        val headerColor = if (message.level >= LogLevel.WARNING) color else colors.secondary
        buildAnnotatedString {
            withStyle(SpanStyle(color = headerColor)) {
                append(capitalized(message.level.name))
                if (message.label != DEFAULT_LABEL) append("・${capitalized(message.label)}")
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                top = 8.dp,
                bottom = 8.dp,
                end = 12.dp,
            ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            CellHeader(
                info = info,
                createdAt = message.createdAt,
                isPinned = message.isPinned,
                settings = settings.header,
            )
            Label(
                text = remember(message.text) { message.text.take(MESSAGE_PREVIEW_LENGTH) },
                style = textStyle(size = settings.content.fontSize, color = color),
                maxLines = settings.content.lineLimit,
            )
        }
    }
}

private fun capitalized(text: String): String = text.lowercase().replaceFirstChar { it.uppercase() }
