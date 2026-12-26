package org.abolestan.pulse.platform

import androidx.compose.runtime.Composable

@Composable
expect fun rememberArchivePicker(onPicked: (PickedArchive) -> Unit): () -> Unit

@Composable
expect fun rememberLocalNetworkRequest(onFinished: () -> Unit): () -> Unit

@Composable
expect fun isMotionReduced(): Boolean

@Composable
expect fun rememberSettingsOpener(): (() -> Unit)?
