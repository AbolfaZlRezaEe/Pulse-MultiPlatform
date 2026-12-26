package org.abolestan.pulse.ui.state

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope

val LocalInspectorScope = staticCompositionLocalOf<CoroutineScope> { error("CoroutineScope is not provided") }
