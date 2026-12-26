package org.abolestan.pulsios.ui.console

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.abolestan.pulsios.export.ShareFormat
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.format.formatBody
import org.abolestan.pulsios.model.InspectorEntry
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.query.ConsoleMode
import org.abolestan.pulsios.query.filter.CustomField
import org.abolestan.pulsios.query.filter.CustomFilter
import org.abolestan.pulsios.query.filter.MatchRule
import org.abolestan.pulsios.query.filter.StringOptions
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_copy
import org.abolestan.pulsios.resources.inspector_copy_host
import org.abolestan.pulsios.resources.inspector_copy_message
import org.abolestan.pulsios.resources.inspector_copy_request
import org.abolestan.pulsios.resources.inspector_copy_response
import org.abolestan.pulsios.resources.inspector_copy_url
import org.abolestan.pulsios.resources.inspector_hide
import org.abolestan.pulsios.resources.inspector_hide_label
import org.abolestan.pulsios.resources.inspector_hide_level
import org.abolestan.pulsios.resources.inspector_host_value
import org.abolestan.pulsios.resources.inspector_open_on_mac
import org.abolestan.pulsios.resources.inspector_pin
import org.abolestan.pulsios.resources.inspector_share_as_curl
import org.abolestan.pulsios.resources.inspector_share_as_html
import org.abolestan.pulsios.resources.inspector_share_as_pdf
import org.abolestan.pulsios.resources.inspector_share_as_text
import org.abolestan.pulsios.resources.inspector_share_ellipsis
import org.abolestan.pulsios.resources.inspector_show
import org.abolestan.pulsios.resources.inspector_show_label
import org.abolestan.pulsios.resources.inspector_show_level
import org.abolestan.pulsios.resources.inspector_unpin
import org.abolestan.pulsios.resources.inspector_url_value
import org.abolestan.pulsios.ui.component.MenuEntry
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.LocalInspectorScope
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun shareEntries(
    controller: InspectorController,
    entries: () -> List<InspectorEntry>,
    isCurlIncluded: Boolean,
): List<MenuEntry.Action> {
    val scope = LocalInspectorScope.current
    return listOfNotNull(
        Res.string.inspector_share_as_text to ShareFormat.TEXT,
        Res.string.inspector_share_as_html to ShareFormat.HTML,
        Res.string.inspector_share_as_pdf to ShareFormat.PDF,
        (Res.string.inspector_share_as_curl to ShareFormat.CURL).takeIf { isCurlIncluded },
    ).map { (title, format) ->
        MenuEntry.Action(
            title = stringResource(title),
            icon = InspectorIcons.share,
            onClick = { scope.launch { controller.share(entries(), format) } },
        )
    }
}

@Composable
internal fun entryMenu(
    controller: InspectorController,
    entry: InspectorEntry,
    isDetails: Boolean = false,
): List<MenuEntry> {
    val scope = LocalInspectorScope.current
    val share = shareEntries(controller, { listOf(entry) }, entry is InspectorEntry.Task)
    val shareTitle = stringResource(Res.string.inspector_share_ellipsis)
    val copyTitle = stringResource(Res.string.inspector_copy)
    val copyUrl = stringResource(Res.string.inspector_copy_url)
    val copyHost = stringResource(Res.string.inspector_copy_host)
    val copyRequest = stringResource(Res.string.inspector_copy_request)
    val copyResponse = stringResource(Res.string.inspector_copy_response)
    val copyMessage = stringResource(Res.string.inspector_copy_message)
    val openOnMac = stringResource(Res.string.inspector_open_on_mac)
    val remote by controller.remoteState.collectAsState()
    val levelName = (entry as? InspectorEntry.Message)?.message?.level?.name.orEmpty().lowercase()
        .replaceFirstChar { it.uppercase() }
    val showTitle = stringResource(Res.string.inspector_show)
    val hideTitle = stringResource(Res.string.inspector_hide)
    val url = (entry as? InspectorEntry.Task)?.task?.url.orEmpty()
    val parts = UrlParts(url)
    val hostTitle = stringResource(Res.string.inspector_host_value, parts.host)
    val urlTitle = stringResource(Res.string.inspector_url_value, parts.path)
    val pinTitle = stringResource(if (entry.isPinned) Res.string.inspector_unpin else Res.string.inspector_pin)

    fun addFilter(
        field: CustomField,
        value: String,
        isInverted: Boolean,
    ) {
        val filter = CustomFilter(
            id = controller.store.newId(),
            field = field,
            value = value,
            options = StringOptions(rule = MatchRule.MATCHES),
            isInverted = isInverted,
            isFocus = !isInverted,
        )
        val others = controller.filters.customFilters.filterNot { it.isFocus && !isInverted }
        controller.filters = controller.filters.copy(customFilters = others + filter)
    }

    fun copyBody(
        task: NetworkTaskRecord,
        isRequest: Boolean,
    ) = scope.launch {
        val text = withContext(controller.computeDispatcher) {
            val body = if (isRequest) task.requestBody else task.responseBody
            controller.body(task, isRequest)?.let { formatBody(it, body?.contentType).text }.orEmpty()
        }
        controller.platform.copyText(text)
    }

    val menu = mutableListOf<MenuEntry>()
    menu += MenuEntry.Submenu(shareTitle, InspectorIcons.share, share)
    if (entry is InspectorEntry.Task) {
        val task = entry.task
        menu += MenuEntry.Submenu(
            title = copyTitle,
            icon = InspectorIcons.copy,
            entries = listOfNotNull(
                MenuEntry.Action(copyUrl) { controller.platform.copyText(task.url) },
                MenuEntry.Action(copyHost) { controller.platform.copyText(parts.host) },
                MenuEntry.Action(copyRequest) { copyBody(task, true) }.takeIf { task.requestBodySize > 0 },
                MenuEntry.Action(copyResponse) { copyBody(task, false) }.takeIf { task.responseBodySize > 0 },
            ),
        )
        if (!isDetails && controller.settings.mode == ConsoleMode.NETWORK) {
            menu += MenuEntry.Divider
            menu += MenuEntry.Submenu(
                title = showTitle,
                icon = InspectorIcons.eye,
                entries = listOf(
                    MenuEntry.Action(hostTitle) { addFilter(CustomField.HOST, parts.host, false) },
                    MenuEntry.Action(urlTitle) { addFilter(CustomField.URL, url, false) },
                ),
            )
            menu += MenuEntry.Submenu(
                title = hideTitle,
                icon = InspectorIcons.eyeSlash,
                entries = listOf(
                    MenuEntry.Action(hostTitle) { addFilter(CustomField.HOST, parts.host, true) },
                    MenuEntry.Action(urlTitle) { addFilter(CustomField.URL, url, true) },
                ),
            )
        }
    } else if (entry is InspectorEntry.Message) {
        val message = entry.message
        menu += MenuEntry.Action(copyMessage, InspectorIcons.copy) { controller.platform.copyText(message.text) }
        menu += MenuEntry.Divider
        menu += MenuEntry.Submenu(
            title = showTitle,
            icon = InspectorIcons.eye,
            entries = listOf(
                MenuEntry.Action(stringResource(Res.string.inspector_show_label, message.label)) {
                    controller.filters = controller.filters.copy(
                        labels = setOf(message.label),
                        hiddenLabels = emptySet(),
                    )
                },
                MenuEntry.Action(stringResource(Res.string.inspector_show_level, levelName)) {
                    controller.filters = controller.filters.copy(levels = setOf(message.level))
                },
            ),
        )
        menu += MenuEntry.Submenu(
            title = hideTitle,
            icon = InspectorIcons.eyeSlash,
            entries = listOf(
                MenuEntry.Action(stringResource(Res.string.inspector_hide_label, message.label)) {
                    controller.filters = controller.filters.copy(
                        hiddenLabels = controller.filters.hiddenLabels + message.label,
                    )
                },
                MenuEntry.Action(stringResource(Res.string.inspector_hide_level, levelName)) {
                    controller.filters = controller.filters.copy(levels = controller.filters.levels - message.level)
                },
            ),
        )
    }
    if (entry is InspectorEntry.Task) {
        val custom = controller.delegate.menuEntries(entry.task)
        if (custom.isNotEmpty()) menu += listOf(MenuEntry.Divider) + custom
    }
    menu += MenuEntry.Divider
    if (remote.isOpenOnMacSupported) {
        menu += MenuEntry.Action(
            title = openOnMac,
            icon = InspectorIcons.laptop,
            isEnabled = remote.canOpenOnMac,
        ) { controller.openOnMac(entry) }
    }
    menu += MenuEntry.Action(pinTitle, InspectorIcons.pin) {
        controller.store.setPinned(entry.id, !entry.isPinned)
    }
    return menu
}
