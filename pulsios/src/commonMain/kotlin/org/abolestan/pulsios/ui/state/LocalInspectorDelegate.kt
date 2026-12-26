package org.abolestan.pulsios.ui.state

import androidx.compose.runtime.staticCompositionLocalOf
import org.abolestan.pulsios.display.DefaultInspectorDelegate
import org.abolestan.pulsios.display.InspectorDelegate

internal val LocalInspectorDelegate = staticCompositionLocalOf<InspectorDelegate> { DefaultInspectorDelegate }
