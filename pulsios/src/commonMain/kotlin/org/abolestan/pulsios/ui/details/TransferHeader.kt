package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.stream.StreamSummary
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_body_label
import org.abolestan.pulsios.resources.inspector_events_label
import org.abolestan.pulsios.resources.inspector_headers_label
import org.abolestan.pulsios.resources.inspector_received
import org.abolestan.pulsios.resources.inspector_sent
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.console.stateColor
import org.abolestan.pulsios.ui.console.statusTitle
import org.abolestan.pulsios.ui.theme.InspectorIcon
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TransferHeader(task: NetworkTaskRecord) {
    val colors = LocalInspectorColors.current
    val transfer = task.metrics?.transferSize
    val stream = task.stream
    if (stream != null && (transfer == null || task.state == TaskState.PENDING)) {
        StreamHeader(stream)
        return
    }
    if (transfer != null && task.state != TaskState.PENDING) {
        TransferColumns {
            TransferColumn(
                icon = InspectorIcons.arrowUpCircle,
                title = stringResource(Res.string.inspector_sent),
                total = transfer.totalBytesSent,
                rows = transferRows(transfer.requestHeaderBytesSent, transfer.requestBodyBytesSent),
            )
            TransferDivider()
            TransferColumn(
                icon = InspectorIcons.arrowDownCircle,
                title = stringResource(Res.string.inspector_received),
                total = transfer.totalBytesReceived,
                rows = transferRows(transfer.responseHeaderBytesReceived, transfer.responseBodyBytesReceived),
            )
        }
        return
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (task.state == TaskState.PENDING) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = colors.secondary)
                Label(
                    text = statusTitle(task),
                    style = textStyle(size = 17, color = colors.secondary),
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        } else {
            Symbol(
                icon = statusIcon(task.state),
                tint = stateColor(task.state, colors),
                size = 64.dp,
            )
        }
    }
}

@Composable
private fun transferRows(
    headers: Long,
    body: Long,
): List<Pair<String, String>> = listOf(
    stringResource(Res.string.inspector_headers_label) to formatBytes(headers),
    stringResource(Res.string.inspector_body_label) to formatBytes(body),
)

@Composable
private fun StreamHeader(stream: StreamSummary) {
    val events = stringResource(Res.string.inspector_events_label)
    TransferColumns {
        TransferColumn(
            icon = InspectorIcons.arrowUpCircle,
            title = stringResource(Res.string.inspector_sent),
            total = stream.sentBytes,
            rows = listOf(events to "${stream.sentCount}"),
        )
        TransferDivider()
        TransferColumn(
            icon = InspectorIcons.arrowDownCircle,
            title = stringResource(Res.string.inspector_received),
            total = stream.receivedBytes,
            rows = listOf(events to "${stream.receivedCount}"),
        )
    }
}

@Composable
private fun TransferColumns(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp)
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.Center,
        content = content,
    )
}

@Composable
private fun TransferDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 32.dp)
            .width(1.dp)
            .fillMaxHeight()
            .background(LocalInspectorColors.current.gray4),
    )
}

internal fun statusIcon(state: TaskState): InspectorIcon = when (state) {
    TaskState.PENDING -> InspectorIcons.clock
    TaskState.SUCCESS -> InspectorIcons.checkCircleFill
    TaskState.FAILURE -> InspectorIcons.errorOctagonFill
}

@Composable
private fun TransferColumn(
    icon: InspectorIcon,
    title: String,
    total: Long,
    rows: List<Pair<String, String>>,
) {
    val colors = LocalInspectorColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Symbol(icon, colors.primary, 36.dp)
            Column {
                val style = textStyle(
                    size = 17,
                    color = colors.primary,
                    weight = FontWeight.SemiBold,
                )
                Label(title, style)
                Label(formatBytes(total), style)
            }
        }
        Spacer(Modifier.height(8.dp))
        rows.forEach { (name, value) ->
            val text = buildAnnotatedString {
                withStyle(SpanStyle(color = colors.secondary)) { append(name) }
                append(" $value")
            }
            BasicText(
                text = text,
                style = textStyle(
                    size = 13,
                    color = colors.primary,
                    lineHeight = 20.sp,
                ),
            )
        }
    }
}
