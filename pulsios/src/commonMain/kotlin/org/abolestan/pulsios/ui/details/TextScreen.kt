package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.export.TaskRenderer
import org.abolestan.pulsios.export.curlCommand
import org.abolestan.pulsios.export.streamTranscript
import org.abolestan.pulsios.format.BodyKind
import org.abolestan.pulsios.format.SpanList
import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.format.TokenKind
import org.abolestan.pulsios.format.bodyKind
import org.abolestan.pulsios.format.formatBody
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.hexDump
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_body_unavailable
import org.abolestan.pulsios.resources.inspector_browser_preview
import org.abolestan.pulsios.resources.inspector_code
import org.abolestan.pulsios.resources.inspector_copy
import org.abolestan.pulsios.resources.inspector_curl_representation
import org.abolestan.pulsios.resources.inspector_decoding_error
import org.abolestan.pulsios.resources.inspector_description
import org.abolestan.pulsios.resources.inspector_domain
import org.abolestan.pulsios.resources.inspector_empty
import org.abolestan.pulsios.resources.inspector_empty_request
import org.abolestan.pulsios.resources.inspector_empty_response
import org.abolestan.pulsios.resources.inspector_error
import org.abolestan.pulsios.resources.inspector_events
import org.abolestan.pulsios.resources.inspector_hex
import org.abolestan.pulsios.resources.inspector_image
import org.abolestan.pulsios.resources.inspector_open_in_browser
import org.abolestan.pulsios.resources.inspector_pdf_preview
import org.abolestan.pulsios.resources.inspector_pdf_preview_unavailable
import org.abolestan.pulsios.resources.inspector_request
import org.abolestan.pulsios.resources.inspector_request_body
import org.abolestan.pulsios.resources.inspector_request_body_unavailable
import org.abolestan.pulsios.resources.inspector_request_headers
import org.abolestan.pulsios.resources.inspector_resolution
import org.abolestan.pulsios.resources.inspector_response_body
import org.abolestan.pulsios.resources.inspector_response_body_deleted
import org.abolestan.pulsios.resources.inspector_response_headers
import org.abolestan.pulsios.resources.inspector_share
import org.abolestan.pulsios.resources.inspector_size
import org.abolestan.pulsios.resources.inspector_text
import org.abolestan.pulsios.resources.inspector_type
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.GlassButton
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.component.MessageDialog
import org.abolestan.pulsios.ui.component.NavigationBar
import org.abolestan.pulsios.ui.component.Placeholder
import org.abolestan.pulsios.ui.component.PopupMenu
import org.abolestan.pulsios.ui.component.SectionTitle
import org.abolestan.pulsios.ui.component.Segmented
import org.abolestan.pulsios.ui.console.shareEntries
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorRoute
import org.abolestan.pulsios.ui.state.LocalInspectorScope
import org.abolestan.pulsios.ui.state.TextSource
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TextScreen(
    controller: InspectorController,
    task: NetworkTaskRecord,
    route: InspectorRoute.Text,
) {
    val colors = LocalInspectorColors.current
    val scope = LocalInspectorScope.current
    val source = route.source
    val isBody = source == TextSource.REQUEST_BODY || source == TextSource.RESPONSE_BODY
    val isRequest = source == TextSource.REQUEST_BODY
    val title = stringResource(
        when (source) {
            TextSource.REQUEST_BODY -> Res.string.inspector_request_body
            TextSource.RESPONSE_BODY -> Res.string.inspector_response_body
            TextSource.REQUEST_HEADERS -> Res.string.inspector_request_headers
            TextSource.RESPONSE_HEADERS -> Res.string.inspector_response_headers
            TextSource.REQUEST_DETAILS -> Res.string.inspector_request
            TextSource.CURL -> Res.string.inspector_curl_representation
            TextSource.ERROR_DETAILS -> Res.string.inspector_error
            TextSource.STREAM_EVENTS -> Res.string.inspector_events
        },
    )
    var isBodyMissing by remember(task.requestBody, task.responseBody, source) { mutableStateOf(false) }
    val body by produceState<ByteArray?>(null, task.requestBody, task.responseBody, source) {
        value = if (isBody) withContext(controller.computeDispatcher) { controller.body(task, isRequest) } else null
        isBodyMissing = isBody && value == null
    }
    val record = if (isRequest) task.requestBody else task.responseBody
    val contentType = record?.contentType
    val domain = stringResource(Res.string.inspector_domain)
    val code = stringResource(Res.string.inspector_code)
    val description = stringResource(Res.string.inspector_description)
    val empty = stringResource(Res.string.inspector_empty)
    val decodingError = task.error?.decodingError?.takeIf { source == TextSource.RESPONSE_BODY }
    val decodingRows = task.error?.decodingError?.let { decodingErrorRows(it) }.orEmpty()
    var isErrorShown by remember { mutableStateOf(false) }
    var isHex by remember { mutableStateOf(false) }
    val content by produceState<StyledContent?>(null, task, body, source, isHex) {
        value = withContext(controller.computeDispatcher) {
            val request = if (controller.settings.isShowingCurrentRequest) {
                task.currentRequest ?: task.originalRequest
            } else {
                task.originalRequest
            }
            when (source) {
                TextSource.REQUEST_BODY, TextSource.RESPONSE_BODY -> body?.let {
                    if (isHex) hexDump(it) else formatBody(it, contentType, decodingError)
                }
                TextSource.REQUEST_HEADERS -> headerContent(request.headers, empty)
                TextSource.RESPONSE_HEADERS -> headerContent(task.response?.headers.orEmpty(), empty)
                TextSource.REQUEST_DETAILS -> TaskRenderer(
                    readBody = controller::body,
                    streamEvents = controller.store::storedStreamEvents,
                ).full(task).build()
                TextSource.STREAM_EVENTS -> streamTranscript(controller.store.streamEvents(task))
                TextSource.CURL -> StyledContent(curlCommand(task, controller.body(task, true)))
                TextSource.ERROR_DETAILS -> task.error?.let {
                    keyValues(
                        listOf(
                            domain to it.domain,
                            code to it.code.toString(),
                            description to it.description,
                        ) + decodingRows,
                    )
                }
            }
        }
    }
    var isBrowserMenuOpen by remember { mutableStateOf(false) }
    var isShareMenuOpen by remember { mutableStateOf(false) }
    val kind by produceState<BodyKind?>(null, body, contentType) {
        value = body?.let { withContext(controller.computeDispatcher) { bodyKind(it, contentType) } }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        NavigationBar(
            title = title,
            onBack = { controller.backButtonClicked() },
        ) {
            if (kind == BodyKind.HTML) {
                Box {
                    GlassButton(
                        icon = InspectorIcons.safari,
                        description = stringResource(Res.string.inspector_browser_preview),
                        iconSize = 22.dp,
                    ) { isBrowserMenuOpen = true }
                    if (isBrowserMenuOpen) {
                        val open = MenuEntry.Action(stringResource(Res.string.inspector_open_in_browser)) {
                            body?.let(controller.platform::openInBrowser)
                        }
                        PopupMenu(listOf(open)) { isBrowserMenuOpen = false }
                    }
                }
            }
            Box {
                GlassButton(
                    icon = InspectorIcons.share,
                    description = stringResource(Res.string.inspector_share),
                    iconSize = 22.dp,
                ) { isShareMenuOpen = true }
                if (isShareMenuOpen) {
                    val copy = MenuEntry.Action(stringResource(Res.string.inspector_copy), InspectorIcons.copy) {
                        content?.let { controller.platform.copyText(it.text) }
                    }
                    val shareRaw = body?.let { raw ->
                        MenuEntry.Action(formatBytes(raw.size.toLong()), InspectorIcons.document) {
                            scope.launch {
                                controller.platform.shareFile(
                                    name = "body.${extension(contentType)}",
                                    data = raw,
                                    mimeType = contentType?.substringBefore(';') ?: "application/octet-stream",
                                )
                            }
                        }
                    }
                    val share = shareEntries(
                        controller = controller,
                        entries = { listOf(InspectorEntry.Task(task)) },
                        isCurlIncluded = false,
                    )
                    PopupMenu(listOfNotNull(copy, shareRaw) + share) { isShareMenuOpen = false }
                }
            }
        }
        if (isBody && (kind == BodyKind.BINARY || kind == BodyKind.TEXT || kind == BodyKind.HTML)) {
            Segmented(
                options = listOf(
                    stringResource(Res.string.inspector_text),
                    stringResource(Res.string.inspector_hex),
                ),
                selected = if (isHex) 1 else 0,
                onSelect = { isHex = it == 1 },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 4.dp),
            )
        }
        val data = body
        when {
            isBody && (record == null || isBodyMissing) -> MissingBody(task, isRequest)
            kind == BodyKind.IMAGE && data != null -> ImageBody(controller, data, contentType)
            kind == BodyKind.PDF && data != null -> PdfBody(controller, data)
            else -> TextViewer(
                content = content,
                initialSearch = route.searchTerm,
                initialMatch = route.matchIndex,
                initialOptions = if (route.searchTerm.isEmpty()) StringOptions() else controller.settings.searchOptions,
                dispatcher = controller.computeDispatcher,
                onErrorClick = { isErrorShown = true },
            )
        }
    }
    if (isErrorShown) {
        MessageDialog(
            title = stringResource(Res.string.inspector_decoding_error),
            text = decodingRows.drop(1).joinToString("\n") { (key, value) -> "$key: $value" },
            onDismiss = { isErrorShown = false },
        )
    }
}

private fun extension(contentType: String?): String =
    contentType?.substringBefore(';')?.substringAfter('/')?.substringBefore('+')?.ifEmpty { null } ?: "bin"

private fun keyValues(values: List<Pair<String, String>>): StyledContent {
    val builder = StringBuilder()
    val spans = SpanList()
    values.forEach { (key, value) ->
        val start = builder.length
        builder.append(key)
        spans.add(start, builder.length, TokenKind.STRING)
        builder.append(": ").append(value).append('\n')
    }
    return StyledContent(builder.toString().trimEnd('\n'), spans)
}

private fun headerContent(
    headers: Map<String, String>,
    empty: String,
): StyledContent {
    if (headers.isEmpty()) return StyledContent(empty)
    return keyValues(
        headers.entries
            .sortedWith(compareBy({ it.key.contains("cookie", ignoreCase = true) }, { it.key.lowercase() }))
            .map { it.key to it.value },
    )
}

@Composable
private fun MissingBody(
    task: NetworkTaskRecord,
    isRequest: Boolean,
) {
    val size = if (isRequest) task.requestBodySize else task.responseBodySize
    if (size == 0L) {
        Placeholder(
            icon = InspectorIcons.noSign,
            title = stringResource(
                if (isRequest) Res.string.inspector_empty_request else Res.string.inspector_empty_response,
            ),
        )
        return
    }
    Placeholder(
        icon = InspectorIcons.exclamationCircle,
        title = stringResource(Res.string.inspector_body_unavailable),
        subtitle = stringResource(
            if (isRequest) {
                Res.string.inspector_request_body_unavailable
            } else {
                Res.string.inspector_response_body_deleted
            },
        ),
    )
}

@Composable
private fun ImageBody(
    controller: InspectorController,
    data: ByteArray,
    contentType: String?,
) {
    val colors = LocalInspectorColors.current
    val image by produceState<ImageBitmap?>(null, data) {
        value = withContext(controller.computeDispatcher) { runCatching { data.decodeToImageBitmap() }.getOrNull() }
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.groupedBackground),
    ) {
        item {
            image?.let {
                Image(
                    bitmap = it,
                    contentDescription = stringResource(Res.string.inspector_image),
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                )
            }
            SectionTitle(stringResource(Res.string.inspector_image))
            Card {
                val values = listOfNotNull(
                    image?.let { stringResource(Res.string.inspector_resolution) to "${it.width} × ${it.height} px" },
                    stringResource(Res.string.inspector_size) to formatBytes(data.size.toLong()),
                    stringResource(Res.string.inspector_type) to (contentType ?: "–"),
                )
                values.forEach { (key, value) ->
                    FormRow {
                        Label(
                            text = key,
                            style = textStyle(size = 17, color = colors.pink),
                            modifier = Modifier.weight(1f),
                        )
                        Label(value, textStyle(size = 17, color = colors.secondary))
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfBody(
    controller: InspectorController,
    data: ByteArray,
) {
    val pages by produceState<List<ImageBitmap>?>(null, data) {
        value = withContext(controller.computeDispatcher) { controller.platform.pdfPages(data) }
    }
    val loaded = pages ?: return
    if (loaded.isEmpty()) {
        Placeholder(
            icon = InspectorIcons.document,
            title = stringResource(Res.string.inspector_pdf_preview),
            subtitle = stringResource(Res.string.inspector_pdf_preview_unavailable),
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(loaded.size) {
            Image(
                bitmap = loaded[it],
                contentDescription = stringResource(Res.string.inspector_pdf_preview),
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
