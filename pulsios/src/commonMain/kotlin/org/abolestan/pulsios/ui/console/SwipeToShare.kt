package org.abolestan.pulsios.ui.console

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_share
import org.abolestan.pulsios.ui.component.Symbol
import org.abolestan.pulsios.ui.state.LocalInspectorScope
import org.abolestan.pulsios.ui.theme.InspectorIcons
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val SHARE_THRESHOLD = 72.dp

@Composable
internal fun SwipeToShare(
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val scope = LocalInspectorScope.current
    val currentOnShare by rememberUpdatedState(onShare)
    var offset by remember { mutableFloatStateOf(0f) }
    val isRevealed by remember { derivedStateOf { offset < 0f } }

    fun settle() {
        scope.launch { animate(offset, 0f) { value, _ -> offset = value } }
    }

    Box(
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    if (offset <= -SHARE_THRESHOLD.toPx()) currentOnShare()
                    settle()
                },
                onDragCancel = ::settle,
            ) { change, amount ->
                change.consume()
                offset = (offset + amount).coerceIn(-size.width.toFloat(), 0f)
            }
        },
    ) {
        if (isRevealed) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(LocalInspectorColors.current.accent)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Symbol(
                    icon = InspectorIcons.share,
                    tint = LocalInspectorColors.current.onAccent,
                    size = 22.dp,
                    description = stringResource(Res.string.inspector_share),
                )
            }
        }
        Box(Modifier.offset { IntOffset(offset.roundToInt(), 0) }) { content() }
    }
}
