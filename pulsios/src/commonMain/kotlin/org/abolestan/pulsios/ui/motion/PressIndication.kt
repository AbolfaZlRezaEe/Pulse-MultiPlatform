package org.abolestan.pulsios.ui.motion

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.DelegatableNode

internal data class PressIndication(
    val color: Color,
    val isReduced: Boolean,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressIndicationNode(
        interactionSource = interactionSource,
        color = color,
        isReduced = isReduced,
    )
}
