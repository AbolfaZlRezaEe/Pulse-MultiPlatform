package org.abolestan.pulse.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable

@Stable
class PresentationState(initialProgress: Float) {
    val animatable = Animatable(initialProgress)
    val progress: Float
        get() = animatable.value
}
