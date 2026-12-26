package org.abolestan.pulsios.ui.link

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.link.ViewerEntry
import org.abolestan.pulsios.link.ViewerLink
import org.abolestan.pulsios.link.ViewerStatus
import org.abolestan.pulsios.platform.rememberLocalNetworkRequest
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.FormField
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.SectionTitle
import org.abolestan.pulsios.ui.component.Switch
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.details.CardSeparator
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ViewerSection(controller: InspectorController) {
    val link = controller.viewerLink ?: return
    val colors = LocalInspectorColors.current
    val state by link.state.collectAsState()
    var address by remember { mutableStateOf("") }
    val requestAccess = rememberLocalNetworkRequest { link.restartDiscovery() }
    LaunchedEffect(link) { link.restartDiscovery() }
    Spacer(Modifier.height(8.dp))
    Card {
        FormRow {
            Symbol(InspectorIcons.server, colors.accent, 24.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Label(stringResource(Res.string.inspector_link_title), textStyle(size = 17, color = colors.primary))
                Label(stringResource(Res.string.inspector_link_subtitle), textStyle(size = 11, color = colors.secondary))
            }
            Switch(isOn = state.isEnabled, onToggle = link::setEnabled)
        }
    }
    if (!state.isEnabled) return
    SectionTitle(stringResource(Res.string.inspector_link_computers))
    Card {
        if (state.isAccessDenied) {
            FormRow {
                Label(
                    text = stringResource(Res.string.inspector_link_access_denied),
                    style = textStyle(size = 15, color = colors.primary),
                    modifier = Modifier.weight(1f),
                )
                ActionButton(stringResource(Res.string.inspector_link_allow), onClick = requestAccess)
            }
            CardSeparator()
        }
        if (state.viewers.isEmpty()) {
            FormRow {
                Label(
                    text = stringResource(Res.string.inspector_link_searching),
                    style = textStyle(size = 15, color = colors.secondary),
                )
            }
        }
        state.viewers.forEachIndexed { index, viewer ->
            if (index > 0) CardSeparator()
            ViewerRow(viewer, link)
        }
        CardSeparator()
        FormRow {
            Label(stringResource(Res.string.inspector_link_address), textStyle(size = 15, color = colors.primary))
            FormField(
                value = address,
                placeholder = stringResource(Res.string.inspector_link_address_hint),
                onValueChange = { address = it },
                modifier = Modifier.weight(1f),
                isNumeric = false,
            )
            ActionButton(
                text = stringResource(Res.string.inspector_link_add),
                isProminent = false,
                onClick = { link.addAddress(address) },
            )
        }
        if (state.isAddressFailed) {
            Label(
                text = stringResource(Res.string.inspector_link_address_failed),
                style = textStyle(size = 13, color = colors.red, weight = FontWeight.Medium),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ViewerRow(
    viewer: ViewerEntry,
    link: ViewerLink,
) {
    val colors = LocalInspectorColors.current
    val (status, color) = when (viewer.status) {
        ViewerStatus.CONNECTED -> Res.string.inspector_link_connected to colors.green
        ViewerStatus.CONNECTING -> Res.string.inspector_link_connecting to colors.yellow
        ViewerStatus.OFFLINE -> Res.string.inspector_link_offline to colors.gray2
        ViewerStatus.REFUSED -> Res.string.inspector_link_refused to colors.red
        ViewerStatus.AVAILABLE -> Res.string.inspector_link_available to colors.gray2
    }
    FormRow {
        Symbol(InspectorIcons.dot, color, 10.dp)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Label(viewer.name, textStyle(size = 17, color = colors.primary), maxLines = 1)
            Label(stringResource(status), textStyle(size = 13, color = colors.secondary))
        }
        if (viewer.isPaired) {
            ActionButton(
                text = stringResource(Res.string.inspector_link_unpair),
                isProminent = false,
                onClick = { link.unpair(viewer.id) },
            )
        } else {
            ActionButton(stringResource(Res.string.inspector_link_pair), onClick = { link.pair(viewer.id) })
        }
    }
}
