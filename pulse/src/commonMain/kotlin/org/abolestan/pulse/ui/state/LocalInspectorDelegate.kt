package org.abolestan.pulse.ui.state

import androidx.compose.runtime.staticCompositionLocalOf
import org.abolestan.pulse.display.DefaultInspectorDelegate
import org.abolestan.pulse.display.InspectorDelegate

internal val LocalInspectorDelegate = staticCompositionLocalOf<InspectorDelegate> { DefaultInspectorDelegate }
