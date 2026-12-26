package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatDateTime
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.store.InspectorSnapshot
import org.abolestan.pulsios.store.StoreInfo
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.NavigationBar
import org.abolestan.pulsios.ui.component.SectionTitle
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun StoreDetailsScreen(
    controller: InspectorController,
    snapshot: InspectorSnapshot,
) {
    val colors = LocalInspectorColors.current
    val info by produceState<StoreInfo?>(null, snapshot) {
        value = withContext(Dispatchers.IO) { controller.store.info() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground),
    ) {
        NavigationBar(
            title = stringResource(Res.string.inspector_store_details),
            onBack = { controller.backButtonClicked() },
            background = colors.groupedBackground,
        )
        val details = info ?: return
        val logs = (details.totalSize - details.blobsSize).coerceAtLeast(0)
        val free = (details.sizeLimit - details.totalSize).coerceAtLeast(0)
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(Res.string.inspector_size)) {
                Label(
                    text = stringResource(
                        Res.string.inspector_used_of_limit,
                        formatBytes(details.totalSize),
                        formatBytes(details.sizeLimit),
                    ),
                    style = textStyle(size = 13, color = colors.secondary),
                )
            }
            Card {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.fill),
                ) {
                    listOf(logs to colors.accent, details.blobsSize to colors.orange).forEach { (size, color) ->
                        val weight = size.toFloat() / details.sizeLimit
                        if (weight > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(weight.coerceAtMost(1f))
                                    .fillMaxHeight()
                                    .background(color),
                            )
                        }
                    }
                    val rest = free.toFloat() / details.sizeLimit
                    if (rest > 0f) Box(modifier = Modifier.weight(rest))
                }
                InfoRow(stringResource(Res.string.inspector_logs), formatBytes(logs), colors.accent)
                InfoRow(stringResource(Res.string.inspector_blobs), formatBytes(details.blobsSize), colors.orange)
                InfoRow(stringResource(Res.string.inspector_free), formatBytes(free), colors.secondary)
            }
            SectionTitle(stringResource(Res.string.inspector_statistics))
            Card {
                InfoRow(stringResource(Res.string.inspector_created), formatDateTime(details.createdAt))
                InfoRow(stringResource(Res.string.inspector_messages), "${details.messageCount}")
                InfoRow(stringResource(Res.string.inspector_requests), "${details.taskCount}")
                InfoRow(stringResource(Res.string.inspector_blobs_size), formatBytes(details.blobsSize))
            }
            SectionTitle(stringResource(Res.string.inspector_app_info))
            Card {
                val session = snapshot.sessions.firstOrNull { it.id == snapshot.currentSessionId }
                session?.let {
                    InfoRow(stringResource(Res.string.inspector_app), "${it.appName} ${it.appVersion}")
                    InfoRow(stringResource(Res.string.inspector_device), "${it.deviceName} (${it.systemName})")
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    title: String,
    value: String,
    tint: Color? = null,
) {
    val colors = LocalInspectorColors.current
    FormRow {
        Label(title, textStyle(size = 17, color = tint ?: colors.primary))
        Label(
            text = value,
            style = textStyle(size = 17, color = colors.secondary)
                .copy(textAlign = TextAlign.End),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
    }
}
