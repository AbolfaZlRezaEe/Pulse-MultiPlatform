package org.abolestan.pulsios.platform

import java.awt.KeyboardFocusManager
import java.awt.Window
import java.io.File
import javax.swing.SwingUtilities
import kotlin.concurrent.thread

internal object WindowsInspectorDialogs {

    private const val ANY_EXTENSION = "*"

    fun open(onPicked: (File) -> Unit) {
        val owner = activeWindow()
        thread(isDaemon = true) {
            runCatching {
                WindowsFileDialog.open(
                    owner = owner,
                    title = "",
                    extensions = setOf(ANY_EXTENSION),
                    allowMultiple = false,
                ).firstOrNull()
            }
                .onSuccess { file -> file?.let { SwingUtilities.invokeLater { onPicked(it) } } }
                .onFailure { it.printStackTrace() }
        }
    }

    fun save(
        name: String,
        data: ByteArray,
    ) {
        val owner = activeWindow()
        thread(isDaemon = true) {
            runCatching { WindowsFileDialog.save(owner = owner, fileName = name)?.writeBytes(data) }
                .onFailure { it.printStackTrace() }
        }
    }

    private fun activeWindow(): Window? = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
}
