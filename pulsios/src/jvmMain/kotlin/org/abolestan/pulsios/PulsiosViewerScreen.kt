package org.abolestan.pulsios

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import org.abolestan.pulsios.platform.isMotionReduced
import org.abolestan.pulsios.ui.motion.LocalReducedMotion
import org.abolestan.pulsios.ui.state.LocalInspectorScope
import org.abolestan.pulsios.ui.theme.InspectorTheme
import org.abolestan.pulsios.viewer.ViewerContent

/**
 * The viewer content without a window. It starts [viewer] when first shown; you still call [PulsiosViewer.close].
 *
 * @param viewer the server to show.
 * @param modifier applied to the root.
 */
@Composable
fun PulsiosViewerScreen(
    viewer: PulsiosViewer,
    modifier: Modifier = Modifier,
) {
    val incoming by viewer.incomingFiles.collectAsState()
    LaunchedEffect(viewer) { viewer.start() }
    LaunchedEffect(incoming) {
        val file = incoming.firstOrNull() ?: return@LaunchedEffect
        viewer.controller.open(file)
        viewer.incomingFileTaken(file)
    }
    CompositionLocalProvider(
        LocalReducedMotion provides isMotionReduced(),
        LocalInspectorScope provides rememberCoroutineScope(),
    ) {
        InspectorTheme(isSystemInDarkTheme()) {
            ViewerContent(
                controller = viewer.controller,
                platform = viewer.platform,
                modifier = modifier,
            )
        }
    }
}
