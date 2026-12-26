package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.format.requestCookies
import org.abolestan.pulsios.format.responseCookies
import org.abolestan.pulsios.model.ErrorRecord
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_body
import org.abolestan.pulsios.resources.inspector_cookies
import org.abolestan.pulsios.resources.inspector_headers
import org.abolestan.pulsios.resources.inspector_request
import org.abolestan.pulsios.resources.inspector_response
import org.abolestan.pulsios.resources.inspector_curl_representation
import org.abolestan.pulsios.resources.inspector_current
import org.abolestan.pulsios.resources.inspector_events
import org.abolestan.pulsios.resources.inspector_metrics
import org.abolestan.pulsios.resources.inspector_more
import org.abolestan.pulsios.resources.inspector_original
import org.abolestan.pulsios.resources.inspector_request_type
import org.abolestan.pulsios.resources.inspector_response_body
import org.abolestan.pulsios.resources.inspector_share
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.Disclosure
import org.abolestan.pulsios.ui.component.GlassButton
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.NavigationBar
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.SectionTitle
import org.abolestan.pulsios.ui.component.Segmented
import org.abolestan.pulsios.ui.console.entryMenu
import org.abolestan.pulsios.ui.console.shareEntries
import org.abolestan.pulsios.ui.state.DetailsTab
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.LocalInspectorDelegate
import org.abolestan.pulsios.ui.state.TextSource
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

internal const val DETAILS_LIST_TAG = "details_list"

internal fun shortTitle(url: String): String {
    val parts = UrlParts(url)
    return parts.path.trimEnd('/').substringAfterLast('/').ifEmpty { parts.host }
}

@Composable
internal fun TaskDetailsScreen(
    controller: InspectorController,
    task: NetworkTaskRecord,
) {
    val colors = LocalInspectorColors.current
    val delegate = LocalInspectorDelegate.current
    val entry = remember(task) { InspectorEntry.Task(task) }
    var isShareOpen by remember { mutableStateOf(false) }
    var isMoreOpen by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground),
    ) {
        NavigationBar(
            title = shortTitle(task.url),
            subtitle = UrlParts(task.url).host,
            onBack = { controller.backButtonClicked() },
            background = colors.groupedBackground,
        ) {
            Box {
                GlassButton(
                    icon = InspectorIcons.share,
                    description = stringResource(Res.string.inspector_share),
                    iconSize = 22.dp,
                    onClick = { isShareOpen = true },
                )
                if (isShareOpen) {
                    val share = shareEntries(
                        controller = controller,
                        entries = { listOf(entry) },
                        isCurlIncluded = true,
                    )
                    PopupMenu(share) { isShareOpen = false }
                }
            }
            Box {
                GlassButton(
                    icon = InspectorIcons.more,
                    description = stringResource(Res.string.inspector_more),
                    iconSize = 22.dp,
                    onClick = { isMoreOpen = true },
                )
                if (isMoreOpen) {
                    val more = entryMenu(
                        controller = controller,
                        entry = entry,
                        isDetails = true,
                    )
                    PopupMenu(more) { isMoreOpen = false }
                }
            }
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag(DETAILS_LIST_TAG),
        ) {
            item {
                StatusHero(task) {
                    controller.open(InspectorRoute.Text(task.id, TextSource.REQUEST_DETAILS))
                }
                task.error?.let { error -> ErrorCard(controller, task.id, error) }
                SummaryTiles(task)
            }
            task.stream?.let { stream ->
                item {
                    SectionTitle(stream.protocol.title)
                    Card {
                        MenuCell(
                            title = stringResource(Res.string.inspector_events),
                            details = "${stream.eventCount}",
                            isEnabled = stream.eventCount > 0,
                        ) { controller.open(InspectorRoute.Stream(task.id)) }
                    }
                }
            }
            item {
                Segmented(
                    options = listOf(
                        stringResource(Res.string.inspector_request),
                        stringResource(Res.string.inspector_response),
                        stringResource(Res.string.inspector_metrics),
                    ),
                    selected = controller.detailsTab.ordinal,
                    onSelect = { controller.detailsTab = DetailsTab.entries[it] },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    isExpanded = true,
                )
            }
            item(key = controller.detailsTab) {
                Column {
                    when (controller.detailsTab) {
                        DetailsTab.REQUEST -> RequestTab(controller, task)
                        DetailsTab.RESPONSE -> ResponseTab(controller, task)
                        DetailsTab.METRICS -> MetricsTab(controller, task)
                    }
                }
            }
            delegate.detailsView(task)?.let { details ->
                item {
                    Spacer(Modifier.height(16.dp))
                    details()
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun ErrorCard(
    controller: InspectorController,
    taskId: String,
    error: ErrorRecord,
) {
    val colors = LocalInspectorColors.current
    Card(modifier = Modifier.padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { controller.open(InspectorRoute.Text(taskId, TextSource.ERROR_DETAILS)) }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Label(
                text = error.decodingError?.let { decodingErrorSummary(it) } ?: error.description,
                style = textStyle(size = 14, color = colors.primary),
                maxLines = 8,
                modifier = Modifier.weight(1f),
            )
            Disclosure()
        }
    }
}

@Composable
private fun RequestTab(
    controller: InspectorController,
    task: NetworkTaskRecord,
) {
    val isCurrent = controller.settings.isShowingCurrentRequest
    val request = if (isCurrent) task.currentRequest ?: task.originalRequest else task.originalRequest
    SectionTitle(stringResource(Res.string.inspector_request_type)) {
        Segmented(
            options = listOf(
                stringResource(Res.string.inspector_original),
                stringResource(Res.string.inspector_current),
            ),
            selected = if (isCurrent) 1 else 0,
            onSelect = { index ->
                controller.updateSettings { it.copy(isShowingCurrentRequest = index == 1) }
            },
        )
    }
    val openBody = { controller.open(InspectorRoute.Text(task.id, TextSource.REQUEST_BODY)) }
    Card {
        BodyRow(
            title = stringResource(Res.string.inspector_body),
            size = task.requestBodySize,
            onClick = openBody,
        )
        CardSeparator()
        MenuCell(
            title = stringResource(Res.string.inspector_headers),
            details = "${request.headers.size}",
            isEnabled = request.headers.isNotEmpty(),
        ) { controller.open(InspectorRoute.Text(task.id, TextSource.REQUEST_HEADERS)) }
        CardSeparator()
        val cookies = requestCookies(request.headers)
        MenuCell(
            title = stringResource(Res.string.inspector_cookies),
            details = "${cookies.size}",
            isEnabled = cookies.isNotEmpty(),
        ) { controller.open(InspectorRoute.Cookies(task.id, true)) }
        CardSeparator()
        MenuCell(title = stringResource(Res.string.inspector_curl_representation)) {
            controller.open(InspectorRoute.Text(task.id, TextSource.CURL))
        }
    }
    BodyPreview(
        controller = controller,
        task = task,
        isRequest = true,
        onClick = openBody,
    )
}

@Composable
private fun ResponseTab(
    controller: InspectorController,
    task: NetworkTaskRecord,
) {
    val delegate = LocalInspectorDelegate.current
    delegate.responseBodyView(task).takeIf { task.responseBodySize > 0 }?.let { view ->
        SectionTitle(stringResource(Res.string.inspector_response_body))
        view()
        Spacer(Modifier.height(10.dp))
    }
    val headers = task.response?.headers.orEmpty()
    val openBody = { controller.open(InspectorRoute.Text(task.id, TextSource.RESPONSE_BODY)) }
    Card(modifier = Modifier.padding(top = 5.dp)) {
        BodyRow(
            title = stringResource(Res.string.inspector_body),
            size = task.responseBodySize,
            onClick = openBody,
        )
        CardSeparator()
        MenuCell(
            title = stringResource(Res.string.inspector_headers),
            details = "${headers.size}",
            isEnabled = headers.isNotEmpty(),
        ) { controller.open(InspectorRoute.Text(task.id, TextSource.RESPONSE_HEADERS)) }
        CardSeparator()
        val cookies = responseCookies(headers)
        MenuCell(
            title = stringResource(Res.string.inspector_cookies),
            details = "${cookies.size}",
            isEnabled = cookies.isNotEmpty(),
        ) { controller.open(InspectorRoute.Cookies(task.id, false)) }
    }
    BodyPreview(
        controller = controller,
        task = task,
        isRequest = false,
        onClick = openBody,
    )
}

@Composable
private fun MetricsTab(
    controller: InspectorController,
    task: NetworkTaskRecord,
) {
    Card(modifier = Modifier.padding(top = 5.dp)) {
        TransferHeader(task)
        CardSeparator()
        MenuCell(
            title = stringResource(Res.string.inspector_metrics),
            isEnabled = task.metrics != null,
        ) { controller.open(InspectorRoute.Metrics(task.id)) }
    }
}
