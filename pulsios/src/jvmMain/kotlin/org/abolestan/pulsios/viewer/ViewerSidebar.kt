package org.abolestan.pulsios.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.Card
import org.abolestan.pulsios.ui.component.FormRow
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.SectionTitle
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.details.CardSeparator
import org.abolestan.pulsios.ui.link.ActionButton
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ViewerSidebar(
    controller: ViewerController,
    onOpenFile: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    val state by controller.server.state.collectAsState()
    val files by controller.files.files.collectAsState()
    Column(
        modifier = Modifier
            .width(300.dp)
            .fillMaxHeight()
            .background(colors.groupedBackground)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(Res.drawable.svg_ic_pulsios_mark_small),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
            )
            Label(
                text = stringResource(Res.string.inspector_viewer_title),
                style = textStyle(size = 20, color = colors.primary, weight = FontWeight.Bold),
            )
        }
        Card {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Label(
                    text = stringResource(Res.string.inspector_viewer_this_computer),
                    style = textStyle(size = 12, color = colors.secondary),
                )
                Label(state.name, textStyle(size = 15, color = colors.primary, weight = FontWeight.SemiBold))
                Label(
                    text = when {
                        state.isFailed -> stringResource(Res.string.inspector_viewer_start_failed)
                        state.addresses.isEmpty() -> stringResource(Res.string.inspector_viewer_no_network)
                        else -> state.addresses.joinToString("\n") { "$it:${state.port}" }
                    },
                    style = textStyle(size = 13, color = if (state.isFailed) colors.red else colors.secondary),
                )
            }
        }
        SectionTitle(stringResource(Res.string.inspector_viewer_devices))
        Card {
            if (state.devices.isEmpty()) {
                FormRow {
                    Label(
                        text = stringResource(Res.string.inspector_viewer_no_devices),
                        style = textStyle(size = 14, color = colors.secondary),
                    )
                }
            }
            state.devices.forEachIndexed { index, device ->
                if (index > 0) CardSeparator()
                DeviceRow(device, controller)
            }
        }
        SectionTitle(stringResource(Res.string.inspector_viewer_files))
        Card {
            files.forEach { file ->
                FormRow(
                    onClick = { controller.fileSelected(file.id) },
                    modifier = Modifier.background(
                        if (controller.selectedFileId == file.id) colors.accentSoft else colors.card,
                    ),
                ) {
                    Symbol(InspectorIcons.document, colors.accent, 18.dp)
                    Label(
                        text = file.name,
                        style = textStyle(size = 14, color = colors.primary),
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Box(modifier = Modifier.clickable { controller.fileCloseClicked(file.id) }) {
                        Symbol(
                            icon = InspectorIcons.close,
                            tint = colors.secondary,
                            size = 12.dp,
                            description = stringResource(Res.string.inspector_viewer_close_file),
                        )
                    }
                }
                CardSeparator()
            }
            FormRow(onClick = onOpenFile) {
                Label(
                    text = stringResource(Res.string.inspector_open_session_file),
                    style = textStyle(size = 14, color = colors.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: ViewerDevice,
    controller: ViewerController,
) {
    val colors = LocalInspectorColors.current
    val status = stringResource(
        if (device.isOnline) Res.string.inspector_viewer_online else Res.string.inspector_viewer_offline,
    )
    FormRow(
        onClick = { controller.deviceSelected(device.id) },
        modifier = Modifier.background(
            if (controller.selectedDeviceId == device.id) colors.accentSoft else colors.card,
        ),
    ) {
        Symbol(InspectorIcons.dot, if (device.isOnline) colors.green else colors.gray2, 10.dp)
        Column(modifier = Modifier.weight(1f)) {
            Label(device.appName, textStyle(size = 15, color = colors.primary), maxLines = 1)
            Label(
                text = "${device.deviceName} · ${device.platform} · $status",
                style = textStyle(size = 12, color = colors.secondary),
                maxLines = 2,
            )
            if (controller.selectedDeviceId == device.id) {
                ActionButton(
                    text = stringResource(Res.string.inspector_link_unpair),
                    isProminent = false,
                    onClick = { controller.unpairClicked(device) },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
