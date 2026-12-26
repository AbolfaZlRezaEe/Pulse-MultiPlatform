package org.abolestan.pulsios

import java.awt.Dimension
import kotlin.test.Test
import kotlin.test.assertEquals

class InspectorWindowSizeTest {

    @Test
    fun `a large screen should keep the preferred size`() {
        assertEquals(Dimension(520, 860), InspectorWindowSize.fit(Dimension(1920, 1032)))
    }

    @Test
    fun `a small screen should keep the window inside the work area`() {
        assertEquals(Dimension(500, 464), InspectorWindowSize.fit(Dimension(500, 464)))
    }
}
