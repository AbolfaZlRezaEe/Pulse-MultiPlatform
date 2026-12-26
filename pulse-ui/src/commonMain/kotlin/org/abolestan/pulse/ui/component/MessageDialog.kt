package org.abolestan.pulse.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_ok
import org.abolestan.pulse.ui.motion.LocalPresentation
import org.abolestan.pulse.ui.motion.LocalReducedMotion
import org.abolestan.pulse.ui.theme.LocalInspectorColors
import org.abolestan.pulse.ui.theme.textStyle
import org.jetbrains.compose.resources.stringResource

private const val ENTER_SCALE = 0.12f

@Composable
internal fun MessageDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
) {
    val colors = LocalInspectorColors.current
    val presentation = LocalPresentation.current
    val isReduced = LocalReducedMotion.current
    Scrim(onDismiss)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    alpha = presentation.progress
                    val scale = if (isReduced) 1f else 1f + (1f - presentation.progress) * ENTER_SCALE
                    scaleX = scale
                    scaleY = scale
                }
                .width(300.dp)
                .clip(RoundedCornerShape(34.dp))
                .background(colors.sheet)
                .pointerInput(Unit) {}
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Label(
                text = title,
                style = textStyle(
                    size = 17,
                    color = colors.primary,
                    weight = FontWeight.SemiBold,
                ),
                modifier = Modifier.padding(start = 8.dp, top = 6.dp, end = 8.dp),
            )
            Label(
                text = text,
                style = textStyle(size = 15, color = colors.secondary),
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(CircleShape)
                    .background(colors.blue)
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Label(
                    text = stringResource(Res.string.inspector_ok),
                    style = textStyle(
                        size = 17,
                        color = Color.White,
                        weight = FontWeight.Medium,
                    ),
                )
            }
        }
    }
}
