package org.abolestan.pulsios.platform

import java.awt.Toolkit
import java.util.concurrent.TimeUnit

internal object DesktopMotion {
    private const val TIMEOUT_SECONDS = 2L
    private const val GTK_ANIMATIONS = "gnome.Net/EnableAnimations"
    private const val ENABLED = "1"
    private val macCommand = listOf("/usr/bin/defaults", "read", "com.apple.universalaccess", "reduceMotion")

    fun isReduced(): Boolean = runCatching {
        if (DesktopOperatingSystem.current == DesktopOperatingSystem.MAC_OS) {
            isMacMotionReduced()
        } else {
            Toolkit.getDefaultToolkit().getDesktopProperty(GTK_ANIMATIONS) == 0
        }
    }.getOrDefault(false)

    private fun isMacMotionReduced(): Boolean {
        val process = ProcessBuilder(macCommand)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
        if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return false
        }
        return process.inputStream.bufferedReader().readText().trim() == ENABLED
    }
}
