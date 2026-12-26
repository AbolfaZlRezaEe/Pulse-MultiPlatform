package org.abolestan.pulsios.ui.motion

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
internal fun LazyItemScope.animatedItem(isAnimated: Boolean): Modifier = if (isAnimated && !LocalReducedMotion.current) {
    Modifier.animateItem(
        fadeInSpec = controlSpec(),
        placementSpec = controlSpec(),
        fadeOutSpec = controlSpec(),
    )
} else {
    Modifier
}
