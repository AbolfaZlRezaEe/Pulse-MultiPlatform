package org.abolestan.pulsios

import androidx.compose.runtime.Composable
import java.awt.Image

@Composable
fun PulsiosWindow(
    isVisible: Boolean,
    onCloseRequest: () -> Unit,
    iconImages: List<Image> = emptyList(),
) = Unit
