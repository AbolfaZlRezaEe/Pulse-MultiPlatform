package org.abolestan.pulsios.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_back
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NavigationBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = LocalInspectorColors.current.background,
    subtitle: String? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    val colors = LocalInspectorColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .heightIn(min = 58.dp)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GlassButton(
            icon = InspectorIcons.back,
            description = stringResource(Res.string.inspector_back),
            onClick = onBack,
        )
        Column(modifier = Modifier.weight(1f)) {
            Label(
                text = title,
                style = textStyle(
                    size = 22,
                    color = colors.primary,
                    weight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (!subtitle.isNullOrEmpty()) {
                Label(
                    text = subtitle,
                    style = textStyle(size = 12, color = colors.secondary),
                    maxLines = 1,
                )
            }
        }
        if (trailing != null) GlassGroup(content = trailing)
    }
}
