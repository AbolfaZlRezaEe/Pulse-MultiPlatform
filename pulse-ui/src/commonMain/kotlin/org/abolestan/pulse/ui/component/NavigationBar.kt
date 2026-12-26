package org.abolestan.pulse.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_back
import org.abolestan.pulse.ui.theme.InspectorIcons
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NavigationBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = LocalInspectorColors.current.background,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(background)
            .height(58.dp)
            .padding(horizontal = 16.dp),
    ) {
        GlassGroup(modifier = Modifier.align(Alignment.CenterStart)) {
            GlassButton(
                icon = InspectorIcons.back,
                description = stringResource(Res.string.inspector_back),
                onClick = onBack,
            )
        }
        Label(
            text = title,
            style = textStyle(
                size = 17,
                color = LocalInspectorColors.current.primary,
                weight = FontWeight.SemiBold,
            ),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 100.dp),
            maxLines = 1,
        )
        if (trailing != null) {
            GlassGroup(
                modifier = Modifier.align(Alignment.CenterEnd),
                content = trailing,
            )
        }
    }
}
