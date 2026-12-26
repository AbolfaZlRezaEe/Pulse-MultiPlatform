package org.abolestan.pulsios.ui.motion

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

@Composable
internal fun <T : Any> Presentation(
    value: T?,
    content: @Composable (T) -> Unit,
) {
    val isReduced = LocalReducedMotion.current
    val state = remember { PresentationState(0f) }
    var last by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value != null) {
            last = value
            state.animatable.animateTo(1f, screenSpec(isReduced))
        } else if (last != null) {
            state.animatable.animateTo(0f, screenSpec(isReduced))
            last = null
        }
    }
    val shown = value ?: last ?: return
    CompositionLocalProvider(LocalPresentation provides state) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blockInput { value == null },
        ) { content(shown) }
    }
}
