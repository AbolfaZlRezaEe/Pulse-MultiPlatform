package org.abolestan.pulsios.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class PressIndicationNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
    private val isReduced: Boolean,
) : Modifier.Node(), DrawModifierNode {
    private companion object {
        const val PRESSED = 1f
        const val HOVERED = 0.4f
        const val RELEASE_DURATION = 280
    }

    private val strength = Animatable(0f)
    private val active = mutableSetOf<Interaction>()
    private var animation: Job? = null

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press, is HoverInteraction.Enter, is FocusInteraction.Focus ->
                        active += interaction
                    is PressInteraction.Release -> active -= interaction.press
                    is PressInteraction.Cancel -> active -= interaction.press
                    is HoverInteraction.Exit -> active -= interaction.enter
                    is FocusInteraction.Unfocus -> active -= interaction.focus
                }
                update()
            }
        }
    }

    override fun onDetach() {
        active.clear()
        animation = null
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (strength.value > 0f) drawRect(color, alpha = strength.value)
    }

    private fun update() {
        val target = when {
            active.any { it is PressInteraction.Press } -> PRESSED
            active.isNotEmpty() -> HOVERED
            else -> 0f
        }
        val spec: AnimationSpec<Float> = if (isReduced || target == PRESSED) snap() else tween(RELEASE_DURATION)
        animation?.cancel()
        animation = coroutineScope.launch { strength.animateTo(target, spec) }
    }
}
