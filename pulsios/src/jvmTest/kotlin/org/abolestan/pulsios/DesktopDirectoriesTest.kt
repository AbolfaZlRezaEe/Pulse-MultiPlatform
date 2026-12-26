package org.abolestan.pulsios

import org.abolestan.pulsios.platform.DesktopDirectories
import org.abolestan.pulsios.platform.DesktopOperatingSystem
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopDirectoriesTest {
    private companion object {
        const val APPLICATION = "Pulsios"
        const val XDG_CACHE_HOME = "XDG_CACHE_HOME"
        const val RELATIVE_CACHE = "relative/cache"
        const val MAC_CACHE_PATH = "Library/Caches"
        const val LINUX_CACHE_PATH = ".cache"
        const val WINDOWS_LOCAL_PATH = "AppData/Local"
        const val WINDOWS_CACHE_FOLDER = "Cache"
        val USER_HOME: String = File("home").absoluteFile.path
        val ABSOLUTE_CACHE: String = File("xdg-cache").absoluteFile.path
    }

    private fun environment(
        name: String,
        value: String,
    ): (String) -> String? = { key -> value.takeIf { key == name } }

    private fun applicationCache(
        operatingSystem: DesktopOperatingSystem,
        variable: (String) -> String? = { null },
    ): File = DesktopDirectories.applicationCache(
        operatingSystem = operatingSystem,
        userHome = USER_HOME,
        variable = variable,
        applicationName = APPLICATION,
    )

    @Test
    fun `macOS cache outcome should live under library caches`() {
        assertEquals(
            File(File(USER_HOME, MAC_CACHE_PATH), APPLICATION),
            applicationCache(DesktopOperatingSystem.MAC_OS),
        )
    }

    @Test
    fun `linux default cache outcome should live under dot cache`() {
        assertEquals(
            File(File(USER_HOME, LINUX_CACHE_PATH), APPLICATION),
            applicationCache(DesktopOperatingSystem.LINUX),
        )
    }

    @Test
    fun `linux absolute xdg outcome should replace the default root`() {
        assertEquals(
            File(ABSOLUTE_CACHE, APPLICATION),
            applicationCache(DesktopOperatingSystem.LINUX, environment(XDG_CACHE_HOME, ABSOLUTE_CACHE)),
        )
    }

    @Test
    fun `linux relative xdg outcome should be ignored`() {
        assertEquals(
            File(File(USER_HOME, LINUX_CACHE_PATH), APPLICATION),
            applicationCache(DesktopOperatingSystem.LINUX, environment(XDG_CACHE_HOME, RELATIVE_CACHE)),
        )
    }

    @Test
    fun `windows cache without local app data outcome should use app data local`() {
        assertEquals(
            File(File(File(USER_HOME, WINDOWS_LOCAL_PATH), APPLICATION), WINDOWS_CACHE_FOLDER),
            applicationCache(DesktopOperatingSystem.WINDOWS),
        )
    }

    @Test
    fun `os name outcome should map to the matching platform`() {
        assertEquals(DesktopOperatingSystem.MAC_OS, DesktopOperatingSystem.fromName("Mac OS X"))
        assertEquals(DesktopOperatingSystem.LINUX, DesktopOperatingSystem.fromName("Linux"))
        assertEquals(DesktopOperatingSystem.WINDOWS, DesktopOperatingSystem.fromName("Windows 11"))
        assertEquals(DesktopOperatingSystem.OTHER, DesktopOperatingSystem.fromName("FreeBSD"))
    }
}
