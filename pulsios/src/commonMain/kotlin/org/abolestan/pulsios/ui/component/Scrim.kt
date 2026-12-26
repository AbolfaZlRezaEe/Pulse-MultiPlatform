package org.abolestan.pulsios.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import org.abolestan.pulsios.ui.motion.LocalPresentation

@Composable
internal fun Scrim(onClick: () -> Unit) {
    val presentation = LocalPresentation.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = presentation.progress }
            .background(Color(0x33000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
    )
}
