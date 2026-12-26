package org.abolestan.pulse

import androidx.compose.runtime.Composable
import java.awt.Image

@Composable
fun PulseWindow(
    isVisible: Boolean,
    onCloseRequest: () -> Unit,
    iconImages: List<Image> = emptyList(),
) = Unit
