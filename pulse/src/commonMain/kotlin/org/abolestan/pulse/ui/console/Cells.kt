package org.abolestan.pulse.ui.console

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.sp
import org.abolestan.pulse.display.ContentSettings
import org.abolestan.pulse.display.FooterSettings
import org.abolestan.pulse.display.HeaderSettings
import org.abolestan.pulse.display.TaskFormatter
import org.abolestan.pulse.format.formatBytes
import org.abolestan.pulse.format.formatTimestamp
import org.abolestan.pulse.format.statusDescription
import org.abolestan.pulse.model.LogLevel
import org.abolestan.pulse.model.LogMessageRecord
import org.abolestan.pulse.model.NetworkTaskRecord
import org.abolestan.pulse.model.stream.StreamProtocol
import org.abolestan.pulse.model.TaskState
import org.abolestan.pulse.model.TaskType
import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_events_count
import org.abolestan.pulse.resources.inspector_status_closed
import org.abolestan.pulse.resources.inspector_status_connected
import org.abolestan.pulse.resources.inspector_status_downloading
import org.abolestan.pulse.resources.inspector_status_error
import org.abolestan.pulse.resources.inspector_status_pending
import org.abolestan.pulse.resources.inspector_status_streaming
import org.abolestan.pulse.resources.inspector_status_uploading
import org.abolestan.pulse.ui.component.Disclosure
import org.abolestan.pulse.ui.component.Label
import org.abolestan.pulse.ui.component.MenuEntry
import org.abolestan.pulse.ui.component.PopupMenu
import org.abolestan.pulse.ui.component.Separator
import org.abolestan.pulse.ui.component.Symbol
import org.abolestan.pulse.ui.state.LocalInspectorDelegate
import org.abolestan.pulse.ui.theme.InspectorColors
import org.abolestan.pulse.ui.theme.InspectorIcons
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.monoStyle
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

private const val METHOD_SIZE_OFFSET = 2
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
    content: @Composable () -> Unit,
) {
    if (onSwipeShare == null) {
        CellBody(
            onClick = onClick,
            menu = menu,
            modifier = modifier,
            content = content,
        )
    } else {
        SwipeToShare(onSwipeShare, modifier) {
            CellBody(
                onClick = onClick,
                menu = menu,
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
    content: @Composable () -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(LocalInspectorColors.current.background)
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
        Spacer(Modifier)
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
    val title = statusTitle(task)
    val events = task.stream?.let { stream ->
        listOf(stream.protocol.title, stringResource(Res.string.inspector_events_count, stream.eventCount))
    }.orEmpty()
    val info = remember(formatter, settings, title, events, colors) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    color = if (task.state == TaskState.FAILURE) colors.red else colors.primary,
                    fontWeight = FontWeight.Medium,
                ),
            ) { append(title) }
            events.forEach { append(" · $it") }
            val details = formatter.joined(settings.header.fields)
            if (details.isNotEmpty()) append(" · $details")
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 20.dp,
                top = 12.dp,
                bottom = 12.dp,
                end = 12.dp,
            ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
        Symbol(
            icon = InspectorIcons.dot,
            tint = stateColor(task.state, colors),
            size = 10.dp,
            modifier = Modifier.offset(x = (-14).dp, y = 3.dp),
        )
        Disclosure(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 6.dp, y = 3.dp),
        )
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
            if (settings.isMethodShown) {
                withStyle(
                    SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = (settings.fontSize - METHOD_SIZE_OFFSET).sp),
                ) { append(task.method) }
                append(" ")
            }
            if (urlRanges == null) {
                append(formatter.content(settings) ?: "–")
            } else {
                append(highlighted(task.url, urlRanges, colors.secondary, colors.primary))
            }
        }
    }
    BasicText(
        text = text,
        style = cellStyle(
            size = settings.fontSize,
            color = colors.primary,
            isMonospaced = settings.isMonospaced,
        ),
        maxLines = settings.lineLimit,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(end = 10.dp),
    )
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
                start = 20.dp,
                top = 12.dp,
                bottom = 12.dp,
                end = 12.dp,
            ),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                modifier = Modifier.padding(end = 10.dp),
            )
        }
        Disclosure(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 6.dp, y = 3.dp),
        )
    }
}

private fun capitalized(text: String): String = text.lowercase().replaceFirstChar { it.uppercase() }
