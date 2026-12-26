package org.abolestan.pulsios.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

/** An icon made of SVG path data on a 24 by 24 canvas. */
@Immutable
class InspectorIcon(
    private val data: String,
    strokeWidth: Float? = null,
) {
    private companion object {
        const val VIEWPORT = 24f
    }

    private val path: Path by lazy(LazyThreadSafetyMode.NONE) {
        PathParser().parsePathString(data).toPath().apply {
            fillType = if (strokeWidth == null) PathFillType.EvenOdd else PathFillType.NonZero
        }
    }
    private val style = strokeWidth?.let {
        Stroke(
            width = it,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
    } ?: Fill

    fun DrawScope.draw(tint: Color) = scale(size.width / VIEWPORT, Offset.Zero) {
        drawPath(
            path = path,
            color = tint,
            style = style,
        )
    }
}
