package org.abolestan.pulsios.ui.motion

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.PredictiveBackHandler
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.abolestan.pulsios.ui.state.InspectorRoute

private const val PARALLAX = 0.3f
private const val DIM = 0.12f

@Composable
internal fun ScreenStack(
    routes: List<InspectorRoute>,
    isBackEnabled: Boolean,
    onBack: () -> Unit,
    background: @Composable (InspectorRoute?) -> Color,
    root: @Composable () -> Unit,
    content: @Composable (InspectorRoute) -> Unit,
) {
    val isReduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    val state = remember { ScreenStackState(routes) }
    LaunchedEffect(routes) { state.show(routes, screenSpec(isReduced)) }
    PredictiveBackHandler(isBackEnabled) { events ->
        try {
            events.collect { state.drag(it.progress) }
            onBack()
        } catch (exception: CancellationException) {
            scope.launch { state.settle(screenSpec(isReduced)) }
            throw exception
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .blockInput { state.isInputBlocked },
    ) {
        val top = state.layers.lastIndex
        Page(
            state = state,
            depth = top + 1,
            background = background(null),
            content = root,
        )
        state.layers.forEachIndexed { index, layer ->
            key(layer) {
                if (index == top && state.isMoving && !isReduced) Dim(state)
                Page(
                    state = state,
                    depth = top - index,
                    background = background(layer.route),
                ) { content(layer.route) }
            }
        }
    }
}

@Composable
private fun Dim(state: ScreenStackState) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = DIM * state.progress }
            .background(Color.Black),
    )
}

@Composable
private fun Page(
    state: ScreenStackState,
    depth: Int,
    background: Color,
    content: @Composable () -> Unit,
) {
    val isReduced = LocalReducedMotion.current
    val isVisible = depth == 0 || depth == 1 && state.isMoving
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                when {
                    !state.isMoving -> Unit
                    isReduced -> if (depth == 0) alpha = state.progress
                    depth == 0 -> translationX = (1f - state.progress) * size.width
                    else -> translationX = -PARALLAX * state.progress * size.width
                }
            }
            .drawWithContent { if (isVisible) drawContent() }
            .then(if (depth == 0) Modifier else Modifier.clearAndSetSemantics {})
            .background(background)
            .pointerInput(Unit) {}
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 1100.dp)
                .fillMaxSize(),
        ) { content() }
    }
}
