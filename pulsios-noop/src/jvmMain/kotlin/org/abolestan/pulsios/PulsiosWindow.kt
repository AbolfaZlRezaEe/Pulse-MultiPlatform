package org.abolestan.pulsios

import androidx.compose.runtime.Composable
import java.awt.Image

/** Shows no window, and `onCloseRequest` is never called. An `application` block with no other window exits. */
@Composable
fun PulsiosWindow(
    isVisible: Boolean,
    onCloseRequest: () -> Unit,
    iconImages: List<Image> = emptyList(),
) = Unit
