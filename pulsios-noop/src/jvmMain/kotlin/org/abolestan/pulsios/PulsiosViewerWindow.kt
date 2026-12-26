package org.abolestan.pulsios

import androidx.compose.runtime.Composable
import java.awt.Image

@Composable
fun PulsiosViewerWindow(
    viewer: PulsiosViewer,
    onCloseRequest: () -> Unit,
    iconImages: List<Image> = emptyList(),
) = Unit
