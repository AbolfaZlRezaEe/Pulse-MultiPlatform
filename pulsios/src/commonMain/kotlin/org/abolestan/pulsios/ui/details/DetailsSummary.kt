package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatDuration
import org.abolestan.pulsios.format.statusDescription
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_duration
import org.abolestan.pulsios.resources.inspector_received
import org.abolestan.pulsios.resources.inspector_sent
import org.abolestan.pulsios.ui.component.Disclosure
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.console.MethodTag
import org.abolestan.pulsios.ui.console.cardShape
import org.abolestan.pulsios.ui.console.stateColor
import org.abolestan.pulsios.ui.console.statusStripe
import org.abolestan.pulsios.ui.console.statusTitle
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun StatusHero(
    task: NetworkTaskRecord,
    onClick: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    val color = stateColor(task.state, colors)
    val code = task.response?.let { task.statusCode }
    val reason = if (code != null && task.error == null && task.state != TaskState.PENDING) {
        statusDescription(code).removePrefix("$code").trim()
    } else {
        statusTitle(task)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .cardShape()
            .background(colors.card)
            .statusStripe(color)
            .clickable(onClick = onClick)
            .padding(
                start = 18.dp,
                top = 14.dp,
                bottom = 14.dp,
                end = 14.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        when {
            task.state == TaskState.PENDING -> CircularProgressIndicator(
                color = color,
                modifier = Modifier.size(32.dp),
            )
            code != null -> Label(
                text = "$code",
                style = textStyle(
                    size = 36,
                    color = color,
                    weight = FontWeight.Bold,
                ),
            )
            else -> Symbol(statusIcon(task.state), color, 36.dp)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Label(
                text = reason,
                style = textStyle(
                    size = 15,
                    color = colors.primary,
                    weight = FontWeight.SemiBold,
                ),
                maxLines = 2,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MethodTag((task.currentRequest ?: task.originalRequest).method)
                Label(
                    text = UrlParts(task.url).path,
                    style = textStyle(size = 12, color = colors.secondary),
                    maxLines = 3,
                )
            }
        }
        Disclosure()
    }
}

@Composable
internal fun SummaryTiles(task: NetworkTaskRecord) {
    val transfer = task.metrics?.transferSize
    val stream = task.stream
    val sent = transfer?.totalBytesSent ?: stream?.sentBytes ?: task.requestBodySize
    val received = transfer?.totalBytesReceived ?: stream?.receivedBytes ?: task.responseBodySize
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SummaryTile(
            title = stringResource(Res.string.inspector_duration),
            value = if (task.state == TaskState.PENDING) "–" else formatDuration(task.durationMillis),
            modifier = Modifier.weight(1f),
        )
        SummaryTile(
            title = stringResource(Res.string.inspector_sent),
            value = formatBytes(sent),
            modifier = Modifier.weight(1f),
        )
        SummaryTile(
            title = stringResource(Res.string.inspector_received),
            value = formatBytes(received),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SummaryTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalInspectorColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.card)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Label(
            text = title,
            style = textStyle(size = 11, color = colors.secondary),
            maxLines = 1,
        )
        Label(
            text = value,
            style = textStyle(
                size = 17,
                color = colors.primary,
                weight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
    }
}
