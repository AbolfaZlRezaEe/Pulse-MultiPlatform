package org.abolestan.pulsios.ui.link

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulsios.ui.component.Label
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.abolestan.pulsios.ui.theme.textStyle

@Composable
internal fun ActionButton(
    text: String,
    modifier: Modifier = Modifier,
    isProminent: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (isProminent) colors.accent else colors.fill)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Label(
            text = text,
            style = textStyle(
                size = 15,
                color = if (isProminent) colors.onAccent else colors.primary,
                weight = FontWeight.SemiBold,
            ),
            maxLines = 1,
        )
    }
}
