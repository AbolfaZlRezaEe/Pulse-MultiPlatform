package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatDuration
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_empty
import org.abolestan.pulsios.ui.component.Disclosure
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.Separator
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.console.MethodTag
import org.abolestan.pulsios.ui.console.stateColor
import org.abolestan.pulsios.ui.console.statusTitle
import org.abolestan.pulsios.ui.theme.InspectorIcon
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CardSeparator(start: Int = 14) {
    Separator(Modifier.padding(start = start.dp))
}

@Composable
internal fun StatusRow(
    task: NetworkTaskRecord,
    statusCode: Int? = null,
) {
    val colors = LocalInspectorColors.current
    val color = stateColor(task.state, colors)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Symbol(statusIcon(task.state), color, 20.dp)
        Label(
            text = statusTitle(task),
            style = textStyle(
                size = 18,
                color = color,
                weight = FontWeight.Medium,
            ),
            modifier = Modifier.weight(1f),
            maxLines = 2,
        )
        if (task.state != TaskState.PENDING) {
            Label(
                text = formatDuration(task.durationMillis),
                style = textStyle(size = 16, color = colors.secondary)
                    .copy(fontFamily = FontFamily.Monospace),
            )
        }
    }
}

@Composable
internal fun BodyRow(
    title: String,
    size: Long,
    onClick: () -> Unit,
) {
    MenuCell(
        title = title,
        details = if (size > 0) formatBytes(size) else stringResource(Res.string.inspector_empty),
        isEnabled = size > 0,
        onClick = onClick,
    )
}

@Composable
internal fun MenuCell(
    title: String,
    details: String = "",
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isEnabled, onClick = onClick)
            .height(46.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Label(
            text = title,
            style = textStyle(size = 15, color = if (isEnabled) colors.primary else colors.tertiary),
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Label(
            text = details,
            style = textStyle(size = 15, color = if (isEnabled) colors.secondary else colors.tertiary),
        )
        Disclosure()
    }
}

@Composable
internal fun RequestInfoRow(
    task: NetworkTaskRecord,
    onClick: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    val request = task.currentRequest ?: task.originalRequest
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MethodTag(request.method)
        Label(
            text = request.url,
            style = textStyle(size = 15, color = colors.primary),
            maxLines = 4,
            modifier = Modifier.weight(1f),
        )
        Disclosure()
    }
}
