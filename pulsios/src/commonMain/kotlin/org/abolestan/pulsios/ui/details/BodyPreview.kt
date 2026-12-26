package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.format.BodyKind
import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.format.bodyKind
import org.abolestan.pulsios.format.formatBody
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.InspectorColors
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.monoStyle
import org.abolestan.pulsios.ui.theme.tokenColor

internal const val BODY_PREVIEW_TAG = "inspectorBodyPreview"

private const val PREVIEW_BYTES = 256_000L
private const val PREVIEW_LENGTH = 2_000
private const val PREVIEW_LINES = 10

@Composable
internal fun BodyPreview(
    controller: InspectorController,
    task: NetworkTaskRecord,
    isRequest: Boolean,
    onClick: () -> Unit,
) {
    val size = if (isRequest) task.requestBodySize else task.responseBodySize
    if (size <= 0 || size > PREVIEW_BYTES) return
    val record = if (isRequest) task.requestBody else task.responseBody
    val content by produceState<StyledContent?>(null, task.id, record, isRequest) {
        value = withContext(controller.computeDispatcher) {
            val data = controller.body(task, isRequest) ?: return@withContext null
            val kind = bodyKind(data, record?.contentType)
            if (kind == BodyKind.TEXT || kind == BodyKind.HTML) formatBody(data, record?.contentType) else null
        }
    }
    val colors = LocalInspectorColors.current
    val text = remember(content, colors) { content?.let { preview(it, colors) } } ?: return
    Card(modifier = Modifier.padding(top = 10.dp)) {
        BasicText(
            text = text,
            style = monoStyle(size = 12, color = colors.primary),
            maxLines = PREVIEW_LINES,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(BODY_PREVIEW_TAG)
                .clickable(onClick = onClick)
                .background(colors.card)
                .padding(12.dp),
        )
    }
}

private fun preview(
    content: StyledContent,
    colors: InspectorColors,
): AnnotatedString = buildAnnotatedString {
    append(content.text.take(PREVIEW_LENGTH))
    val spans = content.spans
    var index = 0
    while (index < spans.size && spans.start(index) < length) {
        addStyle(
            SpanStyle(color = tokenColor(spans.kind(index), colors)),
            spans.start(index),
            minOf(spans.end(index), length),
        )
        index++
    }
}
