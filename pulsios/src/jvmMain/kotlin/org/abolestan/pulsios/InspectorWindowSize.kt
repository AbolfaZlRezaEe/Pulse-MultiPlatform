package org.abolestan.pulsios

import java.awt.Dimension
import java.awt.GraphicsEnvironment

internal object InspectorWindowSize {

    private const val PREFERRED_WIDTH = 520
    private const val PREFERRED_HEIGHT = 860

    fun workArea(): Dimension = GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds.size

    fun fit(workArea: Dimension): Dimension = Dimension(
        PREFERRED_WIDTH.coerceAtMost(workArea.width),
        PREFERRED_HEIGHT.coerceAtMost(workArea.height),
    )
}
