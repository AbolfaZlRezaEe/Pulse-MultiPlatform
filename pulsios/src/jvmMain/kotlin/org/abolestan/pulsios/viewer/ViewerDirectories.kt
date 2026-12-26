package org.abolestan.pulsios.viewer

import org.abolestan.pulsios.platform.DesktopOperatingSystem
import java.io.File
import java.net.InetAddress

internal object ViewerDirectories {
    private const val NAME = "Pulsios Viewer"
    private const val LINUX_NAME = "pulsios-viewer"
    private const val FALLBACK_NAME = "Computer"

    fun data(): File {
        val home = System.getProperty("user.home")
        return when (DesktopOperatingSystem.current) {
            DesktopOperatingSystem.MAC_OS -> File(home, "Library/Application Support/$NAME")
            DesktopOperatingSystem.WINDOWS -> File(System.getenv("APPDATA") ?: "$home/AppData/Roaming", NAME)
            DesktopOperatingSystem.LINUX, DesktopOperatingSystem.OTHER ->
                File(System.getenv("XDG_DATA_HOME") ?: "$home/.local/share", LINUX_NAME)
        }
    }

    fun computerName(): String = System.getenv("COMPUTERNAME")
        ?: runCatching { InetAddress.getLocalHost().hostName.substringBefore('.') }.getOrNull()
        ?: FALLBACK_NAME
}
