package org.abolestan.pulsios.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.SwingUtilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath

@Composable
internal actual fun rememberArchivePicker(onPicked: (PickedArchive) -> Unit): () -> Unit {
    val currentOnPicked by rememberUpdatedState(onPicked)
    return remember {
        {
            SwingUtilities.invokeLater {
                if (DesktopOperatingSystem.current == DesktopOperatingSystem.WINDOWS) {
                    WindowsInspectorDialogs.open { file ->
                        currentOnPicked(
                            PickedArchive(
                                file = file.toOkioPath(),
                                name = file.name,
                                isTemporary = false,
                            ),
                        )
                    }
                    return@invokeLater
                }
                val dialog = FileDialog(null as Frame?, "", FileDialog.LOAD)
                dialog.isVisible = true
                val directory = dialog.directory
                val name = dialog.file
                if (directory != null && name != null) {
                    currentOnPicked(
                        PickedArchive(
                            file = File(directory, name).toOkioPath(),
                            name = name,
                            isTemporary = false,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
internal actual fun rememberLocalNetworkRequest(onFinished: () -> Unit): () -> Unit = onFinished

@Composable
internal actual fun isMotionReduced(): Boolean {
    val isReduced by produceState(false) {
        value = withContext(Dispatchers.IO) { DesktopMotion.isReduced() }
    }
    return isReduced
}

@Composable
internal actual fun rememberSettingsOpener(): (() -> Unit)? = null
