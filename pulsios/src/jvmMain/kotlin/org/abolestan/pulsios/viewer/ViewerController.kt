package org.abolestan.pulsios.viewer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

internal class ViewerController(
    val server: ViewerServer,
    val files: ViewerFiles,
) {
    var selectedDeviceId by mutableStateOf<String?>(null)
        private set
    var selectedFileId by mutableStateOf<String?>(null)
        private set
    var unpairedDevice by mutableStateOf<ViewerDevice?>(null)
        private set
    var isOpenFailed by mutableStateOf(false)
        private set

    fun deviceSelected(id: String) {
        selectedDeviceId = id
        selectedFileId = null
    }

    fun fileSelected(id: String) {
        selectedFileId = id
        selectedDeviceId = null
    }

    fun fileCloseClicked(id: String) {
        files.close(id)
        if (selectedFileId == id) selectedFileId = null
    }

    fun unpairClicked(device: ViewerDevice) {
        unpairedDevice = device
    }

    fun unpairDismissed() {
        unpairedDevice = null
    }

    fun unpairConfirmed() {
        unpairedDevice?.let { server.unpair(it.id) }
        unpairedDevice = null
        selectedDeviceId = null
    }

    fun openFailureShown() {
        isOpenFailed = false
    }

    suspend fun open(source: File) {
        val opened = files.open(source)
        if (opened == null) {
            isOpenFailed = true
        } else {
            fileSelected(opened.id)
        }
    }
}
