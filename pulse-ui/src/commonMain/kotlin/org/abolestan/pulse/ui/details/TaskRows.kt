package org.abolestan.pulse.ui.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.abolestan.pulse.format.formatBytes
import org.abolestan.pulse.format.formatDuration
import org.abolestan.pulse.model.NetworkTaskRecord
import org.abolestan.pulse.model.TaskState
import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_empty
import org.abolestan.pulse.ui.component.Disclosure
import org.abolestan.pulse.ui.component.Label
import org.abolestan.pulse.ui.component.Separator
import org.abolestan.pulse.ui.component.Symbol
import org.abolestan.pulse.ui.console.stateColor
import org.abolestan.pulse.ui.console.statusTitle
import org.abolestan.pulse.ui.theme.InspectorIcon
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CardSeparator(start: Int = 24) {
    Separator(Modifier.padding(start = start.dp, end = 20.dp))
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
internal fun RequestInfoRow(
    task: NetworkTaskRecord,
    onClick: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    val request = task.currentRequest ?: task.originalRequest
    val text = buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp)) { append(request.method) }
        append(" ${request.url}")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicText(
            text = text,
            style = textStyle(size = 16, color = colors.primary),
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Disclosure()
    }
}

@Composable
internal fun BodyRow(
    icon: InspectorIcon,
    tint: Color,
    title: String,
    size: Long,
    onClick: () -> Unit,
) {
    MenuCell(
        icon = icon,
        tint = tint,
        title = title,
        details = if (size > 0) formatBytes(size) else stringResource(Res.string.inspector_empty),
        isEnabled = size > 0,
        onClick = onClick,
    )
}

@Composable
internal fun MenuCell(
    icon: InspectorIcon,
    tint: Color,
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
            .height(52.dp)
            .padding(start = 22.dp, end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.width(27.dp),
            contentAlignment = Alignment.Center,
        ) {
            Symbol(icon, if (isEnabled) tint else colors.tertiary, 21.dp)
        }
        Label(
            text = title,
            style = textStyle(size = 17, color = if (isEnabled) colors.primary else colors.tertiary),
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        Label(
            text = details,
            style = textStyle(size = 17, color = if (isEnabled) colors.secondary else colors.tertiary),
        )
        Disclosure()
    }
}
