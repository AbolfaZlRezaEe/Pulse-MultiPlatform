package org.abolestan.pulsios.ui.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

@Composable
internal fun Modifier.blockInput(isBlocked: () -> Boolean): Modifier {
    val currentIsBlocked by rememberUpdatedState(isBlocked)
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (currentIsBlocked()) event.changes.forEach { it.consume() }
            }
        }
    }
}
