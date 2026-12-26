package org.abolestan.pulsios.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.abolestan.pulsios.ui.state.InspectorRoute

@Stable
internal class ScreenStackState(routes: List<InspectorRoute>) {
    private companion object {
        const val INTERACTIVE_PROGRESS = 0.9f
    }

    private val animatable = Animatable(1f)
    private var isPopping by mutableStateOf(false)

    var layers by mutableStateOf(layersOf(routes))
        private set
    var isMoving by mutableStateOf(false)
        private set
    val progress: Float
        get() = animatable.value
    val isInputBlocked: Boolean
        get() = isMoving && (isPopping || progress < INTERACTIVE_PROGRESS)

    suspend fun show(
        routes: List<InspectorRoute>,
        spec: AnimationSpec<Float>,
    ) {
        val target = layersOf(routes)
        if (isPopping && layers.dropLast(1) != target) {
            layers = layers.dropLast(1)
            isPopping = false
            isMoving = false
            animatable.snapTo(1f)
        }
        when {
            layers == target -> settle(spec)
            target.size > layers.size -> {
                animatable.snapTo(0f)
                layers = target
                settle(spec)
            }
            target.size < layers.size -> {
                layers = target + layers.last()
                isPopping = true
                isMoving = true
                animatable.animateTo(0f, spec)
                layers = target
                isPopping = false
                isMoving = false
                animatable.snapTo(1f)
            }
            else -> {
                layers = target
                isMoving = false
                animatable.snapTo(1f)
            }
        }
    }

    suspend fun drag(backProgress: Float) {
        if (isPopping || layers.isEmpty()) return
        isMoving = true
        animatable.snapTo(1f - backProgress.coerceIn(0f, 1f))
    }

    suspend fun settle(spec: AnimationSpec<Float>) {
        if (progress < 1f) {
            isMoving = true
            animatable.animateTo(1f, spec)
        }
        isMoving = false
    }

    private fun layersOf(routes: List<InspectorRoute>): List<ScreenLayer> = routes.mapIndexed(::ScreenLayer)
}
