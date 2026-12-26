package org.abolestan.pulsios.ui.state

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope

internal val LocalInspectorScope = staticCompositionLocalOf<CoroutineScope> { error("CoroutineScope is not provided") }
