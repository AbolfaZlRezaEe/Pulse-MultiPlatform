package org.abolestan.pulsios

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Draws nothing. `onClose` is never called. */
@Composable
fun PulsiosScreen(
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) = Unit
