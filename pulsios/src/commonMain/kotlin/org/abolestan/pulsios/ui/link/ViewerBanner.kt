package org.abolestan.pulsios.ui.link

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.link.ViewerLink
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.state.InspectorSheet
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ViewerBanner(
    controller: InspectorController,
    link: ViewerLink,
) {
    val colors = LocalInspectorColors.current
    val state by link.state.collectAsState()
    val viewer = state.newViewer ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.accentSoft)
            .clickable { controller.sheet = InspectorSheet.SETTINGS }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Symbol(InspectorIcons.server, colors.accent, 20.dp)
        Column(modifier = Modifier.weight(1f)) {
            Label(
                text = stringResource(Res.string.inspector_link_found),
                style = textStyle(size = 15, color = colors.primary, weight = FontWeight.SemiBold),
            )
            Label(
                text = stringResource(Res.string.inspector_link_found_hint, viewer.name),
                style = textStyle(size = 13, color = colors.secondary),
                maxLines = 1,
            )
        }
        Box(modifier = Modifier.clickable { link.dismiss(viewer.id) }) {
            Symbol(
                icon = InspectorIcons.close,
                tint = colors.secondary,
                size = 14.dp,
                description = stringResource(Res.string.inspector_close),
            )
        }
    }
}
