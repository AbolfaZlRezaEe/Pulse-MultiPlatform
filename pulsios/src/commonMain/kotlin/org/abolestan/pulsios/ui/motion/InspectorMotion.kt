package org.abolestan.pulsios.ui.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private const val SCREEN_STIFFNESS = 320f
private const val CONTROL_STIFFNESS = 700f
private const val PROGRESS_THRESHOLD = 0.001f
private const val FADE_DURATION = 180

internal val LocalReducedMotion = staticCompositionLocalOf { false }

internal fun screenSpec(isReduced: Boolean): AnimationSpec<Float> = if (isReduced) {
    tween(FADE_DURATION)
} else {
    spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = SCREEN_STIFFNESS,
        visibilityThreshold = PROGRESS_THRESHOLD,
    )
}

@Composable
@ReadOnlyComposable
internal fun <T> controlSpec(): FiniteAnimationSpec<T> = if (LocalReducedMotion.current) {
    snap()
} else {
    spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = CONTROL_STIFFNESS,
    )
}
