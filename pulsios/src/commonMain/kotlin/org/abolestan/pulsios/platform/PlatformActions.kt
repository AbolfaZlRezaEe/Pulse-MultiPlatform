package org.abolestan.pulsios.platform

import androidx.compose.runtime.Composable

@Composable
internal expect fun rememberArchivePicker(onPicked: (PickedArchive) -> Unit): () -> Unit

@Composable
internal expect fun rememberLocalNetworkRequest(onFinished: () -> Unit): () -> Unit

@Composable
internal expect fun isMotionReduced(): Boolean

@Composable
internal expect fun rememberSettingsOpener(): (() -> Unit)?
