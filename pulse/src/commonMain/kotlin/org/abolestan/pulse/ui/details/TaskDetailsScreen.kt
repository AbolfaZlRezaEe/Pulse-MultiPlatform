package org.abolestan.pulse.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import org.abolestan.pulse.format.UrlParts
import org.abolestan.pulse.format.requestCookies
import org.abolestan.pulse.format.responseCookies
import org.abolestan.pulse.model.InspectorEntry
import org.abolestan.pulse.model.NetworkTaskRecord
import org.abolestan.pulse.model.TaskState
import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_curl_representation
import org.abolestan.pulse.resources.inspector_current
import org.abolestan.pulse.resources.inspector_events
import org.abolestan.pulse.resources.inspector_metrics
import org.abolestan.pulse.resources.inspector_more
import org.abolestan.pulse.resources.inspector_original
import org.abolestan.pulse.resources.inspector_request_body
import org.abolestan.pulse.resources.inspector_request_cookies
import org.abolestan.pulse.resources.inspector_request_headers
import org.abolestan.pulse.resources.inspector_request_type
import org.abolestan.pulse.resources.inspector_response_body
import org.abolestan.pulse.resources.inspector_response_cookies
import org.abolestan.pulse.resources.inspector_response_headers
import org.abolestan.pulse.resources.inspector_share
import org.abolestan.pulse.ui.component.Card
import org.abolestan.pulse.ui.component.Disclosure
import org.abolestan.pulse.ui.component.GlassButton
import org.abolestan.pulse.ui.component.Label
import org.abolestan.pulse.ui.component.NavigationBar
import org.abolestan.pulse.ui.component.PopupMenu
import org.abolestan.pulse.ui.component.SectionTitle
import org.abolestan.pulse.ui.component.Segmented
import org.abolestan.pulse.ui.console.entryMenu
import org.abolestan.pulse.ui.console.shareEntries
import org.abolestan.pulse.ui.state.InspectorController
import org.abolestan.pulse.ui.state.InspectorRoute
import org.abolestan.pulse.ui.state.LocalInspectorDelegate
import org.abolestan.pulse.ui.state.TextSource
import org.abolestan.pulse.ui.theme.InspectorIcons
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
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
    val isCurrent = controller.settings.isShowingCurrentRequest
    val request = if (isCurrent) task.currentRequest ?: task.originalRequest else task.originalRequest
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground),
    ) {
        NavigationBar(
            title = shortTitle(task.url),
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
            item { TransferHeader(task) }
            item {
                Card {
                    StatusRow(task)
                    task.error?.let { error ->
                        CardSeparator()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    controller.open(InspectorRoute.Text(task.id, TextSource.ERROR_DETAILS))
                                }
                                .padding(horizontal = 24.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Label(
                                text = error.decodingError?.let { decodingErrorSummary(it) } ?: error.description,
                                style = textStyle(size = 16, color = colors.primary),
                                maxLines = 8,
                                modifier = Modifier.weight(1f),
                            )
                            Disclosure()
                        }
                    }
                    CardSeparator()
                    RequestInfoRow(task) {
                        controller.open(InspectorRoute.Text(task.id, TextSource.REQUEST_DETAILS))
                    }
                }
            }
            task.stream?.let { stream ->
                item {
                    SectionTitle(stream.protocol.title)
                    Card {
                        MenuCell(
                            icon = InspectorIcons.list,
                            tint = colors.blue,
                            title = stringResource(Res.string.inspector_events),
                            details = "${stream.eventCount}",
                            isEnabled = stream.eventCount > 0,
                        ) { controller.open(InspectorRoute.Stream(task.id)) }
                    }
                }
            }
            item {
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
                Card {
                    BodyRow(
                        icon = InspectorIcons.arrowUpCircleFill,
                        tint = colors.blue,
                        title = stringResource(Res.string.inspector_request_body),
                        size = task.requestBodySize,
                    ) { controller.open(InspectorRoute.Text(task.id, TextSource.REQUEST_BODY)) }
                    CardSeparator(start = 62)
                    MenuCell(
                        icon = InspectorIcons.headers,
                        tint = colors.secondary,
                        title = stringResource(Res.string.inspector_request_headers),
                        details = "${request.headers.size}",
                        isEnabled = request.headers.isNotEmpty(),
                    ) { controller.open(InspectorRoute.Text(task.id, TextSource.REQUEST_HEADERS)) }
                    CardSeparator(start = 62)
                    val cookies = requestCookies(request.headers)
                    MenuCell(
                        icon = InspectorIcons.lock,
                        tint = colors.secondary,
                        title = stringResource(Res.string.inspector_request_cookies),
                        details = "${cookies.size}",
                        isEnabled = cookies.isNotEmpty(),
                    ) { controller.open(InspectorRoute.Cookies(task.id, true)) }
                }
            }
            val responseView = delegate.responseBodyView(task).takeIf { task.responseBodySize > 0 }
            if (responseView != null) {
                item {
                    SectionTitle(stringResource(Res.string.inspector_response_body))
                    responseView()
                }
            }
            if (task.state != TaskState.PENDING || task.response != null) {
                item {
                    Spacer(Modifier.height(32.dp))
                    val headers = task.response?.headers.orEmpty()
                    Card {
                        BodyRow(
                            icon = InspectorIcons.arrowDownCircleFill,
                            tint = colors.indigo,
                            title = stringResource(Res.string.inspector_response_body),
                            size = task.responseBodySize,
                        ) { controller.open(InspectorRoute.Text(task.id, TextSource.RESPONSE_BODY)) }
                        CardSeparator(start = 62)
                        MenuCell(
                            icon = InspectorIcons.headers,
                            tint = colors.secondary,
                            title = stringResource(Res.string.inspector_response_headers),
                            details = "${headers.size}",
                            isEnabled = headers.isNotEmpty(),
                        ) { controller.open(InspectorRoute.Text(task.id, TextSource.RESPONSE_HEADERS)) }
                        CardSeparator(start = 62)
                        val cookies = responseCookies(headers)
                        MenuCell(
                            icon = InspectorIcons.lock,
                            tint = colors.secondary,
                            title = stringResource(Res.string.inspector_response_cookies),
                            details = "${cookies.size}",
                            isEnabled = cookies.isNotEmpty(),
                        ) { controller.open(InspectorRoute.Cookies(task.id, false)) }
                    }
                }
            }
            item {
                Spacer(Modifier.height(32.dp))
                Card {
                    MenuCell(
                        icon = InspectorIcons.clock,
                        tint = colors.orange,
                        title = stringResource(Res.string.inspector_metrics),
                        isEnabled = task.metrics != null,
                    ) { controller.open(InspectorRoute.Metrics(task.id)) }
                    CardSeparator(start = 62)
                    MenuCell(
                        icon = InspectorIcons.terminal,
                        tint = colors.secondary,
                        title = stringResource(Res.string.inspector_curl_representation),
                    ) { controller.open(InspectorRoute.Text(task.id, TextSource.CURL)) }
                }
                Spacer(Modifier.height(32.dp))
            }
            delegate.detailsView(task)?.let { details ->
                item {
                    details()
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}
