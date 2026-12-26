package org.abolestan.pulse.ui.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulse.platform.rememberLocalNetworkRequest
import org.abolestan.pulse.platform.rememberSettingsOpener
import org.abolestan.pulse.remote.RemoteBrowserError
import org.abolestan.pulse.remote.RemoteConnectionState
import org.abolestan.pulse.remote.RemoteLogger
import org.abolestan.pulse.remote.RemoteServer
import org.abolestan.pulse.remote.RemoteState
import org.abolestan.pulse.resources.*
import org.abolestan.pulse.ui.component.Card
import org.abolestan.pulse.ui.component.FormRow
import org.abolestan.pulse.ui.component.Label
import org.abolestan.pulse.ui.component.MenuEntry
import org.abolestan.pulse.ui.component.PopupMenu
import org.abolestan.pulse.ui.component.SectionTitle
import org.abolestan.pulse.ui.component.Switch
import org.abolestan.pulse.ui.component.Symbol
import org.abolestan.pulse.ui.details.CardSeparator
import org.abolestan.pulse.ui.state.InspectorController
import org.abolestan.pulse.ui.theme.InspectorIcons
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun RemoteLoggingSection(controller: InspectorController) {
    val logger = controller.remoteLogger ?: return
    val state by controller.remoteState.collectAsState()
    Spacer(Modifier.height(8.dp))
    Card {
        RemoteToggle(state, logger)
        state.selectedServer?.let { name ->
            CardSeparator()
            SelectedDevice(
                name = name,
                state = state,
                onForget = { logger.forget(name) },
            )
        }
    }
    if (!state.isEnabled) return
    SectionTitle(stringResource(Res.string.inspector_remote_devices))
    Card {
        val error = state.browserError
        when {
            error != null -> BrowserError(error)
            state.servers.isEmpty() -> Searching()
            else -> state.servers.forEachIndexed { index, server ->
                if (index > 0) CardSeparator()
                ServerRow(
                    server = server,
                    isSelected = server.name == state.selectedServer,
                    onClick = { controller.serverSelected(server) },
                )
            }
        }
    }
}

@Composable
private fun RemoteToggle(
    state: RemoteState,
    logger: RemoteLogger,
) {
    val colors = LocalInspectorColors.current
    val requestAccess = rememberLocalNetworkRequest { logger.setEnabled(true) }
    FormRow {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(colors.blue)
                .padding(4.dp),
        ) { Symbol(InspectorIcons.wifi, Color.White, 20.dp) }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Label(
                text = stringResource(Res.string.inspector_remote_logging),
                style = textStyle(size = 17, color = colors.primary),
            )
            Label(
                text = stringResource(Res.string.inspector_remote_requirement),
                style = textStyle(size = 11, color = colors.secondary),
            )
        }
        Switch(
            isOn = state.isEnabled,
            onToggle = { if (it) requestAccess() else logger.setEnabled(false) },
        )
    }
}

@Composable
private fun SelectedDevice(
    name: String,
    state: RemoteState,
    onForget: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    var isMenuOpen by remember { mutableStateOf(false) }
    val (status, color) = when (state.connection) {
        RemoteConnectionState.CONNECTED -> Res.string.inspector_remote_connected to colors.green
        RemoteConnectionState.CONNECTING -> Res.string.inspector_remote_connecting to colors.yellow
        RemoteConnectionState.DISCONNECTED -> Res.string.inspector_remote_disconnected to colors.gray2
    }
    FormRow {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Label(name, textStyle(size = 17, color = colors.primary))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Symbol(InspectorIcons.dot, color, 10.dp)
                Label(
                    text = stringResource(status),
                    style = textStyle(size = 15, color = colors.secondary),
                    maxLines = 1,
                )
            }
        }
        if (state.servers.any { it.name == name && it.isProtected }) ProtectedMark()
        Box(modifier = Modifier.clickable { isMenuOpen = true }) {
            Symbol(
                icon = InspectorIcons.more,
                tint = colors.blue,
                size = 22.dp,
                description = stringResource(Res.string.inspector_more),
            )
            if (isMenuOpen) {
                val forget = MenuEntry.Action(
                    title = stringResource(Res.string.inspector_remote_forget),
                    icon = InspectorIcons.trash,
                    isDestructive = true,
                    onClick = onForget,
                )
                PopupMenu(listOf(forget)) { isMenuOpen = false }
            }
        }
    }
}

@Composable
private fun ServerRow(
    server: RemoteServer,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    FormRow(onClick = onClick) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Label(
                text = server.name,
                style = textStyle(
                    size = 17,
                    color = colors.primary,
                    weight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                ),
                maxLines = 1,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (isSelected) Symbol(InspectorIcons.checkmark, colors.blue, 16.dp)
        }
        if (server.isProtected) ProtectedMark()
    }
}

@Composable
private fun ProtectedMark() {
    Symbol(
        icon = InspectorIcons.lockFill,
        tint = LocalInspectorColors.current.gray3,
        size = 18.dp,
        description = stringResource(Res.string.inspector_remote_protected),
    )
}

@Composable
private fun Searching() {
    val colors = LocalInspectorColors.current
    FormRow {
        CircularProgressIndicator(
            color = colors.secondary,
            strokeWidth = 2.dp,
            modifier = Modifier.size(18.dp),
        )
        Label(
            text = stringResource(Res.string.inspector_remote_searching),
            style = textStyle(size = 17, color = colors.secondary),
        )
    }
}

@Composable
private fun BrowserError(error: RemoteBrowserError) {
    val colors = LocalInspectorColors.current
    val openSettings = rememberSettingsOpener()
    Column(
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Label(
            text = stringResource(
                if (error.isAccessDenied) {
                    Res.string.inspector_remote_access_denied
                } else {
                    Res.string.inspector_remote_browser_failed
                },
            ),
            style = textStyle(
                size = 17,
                color = colors.primary,
                weight = FontWeight.SemiBold,
            ),
        )
        Label(
            text = if (error.isAccessDenied) stringResource(Res.string.inspector_remote_access_hint) else error.message,
            style = textStyle(size = 15, color = colors.secondary),
        )
        if (error.isAccessDenied && openSettings != null) {
            Label(
                text = stringResource(Res.string.inspector_remote_open_settings),
                style = textStyle(size = 17, color = colors.blue),
                modifier = Modifier.clickable(onClick = openSettings),
            )
        }
    }
}
