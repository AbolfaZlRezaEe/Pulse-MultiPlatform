package org.abolestan.pulsios.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable

@Stable
internal class PresentationState(initialProgress: Float) {
    val animatable = Animatable(initialProgress)
    val progress: Float
        get() = animatable.value
}
