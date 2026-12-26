package org.abolestan.pulsios.platform

import java.io.File

internal object DesktopDirectories {

    private const val USER_HOME_PROPERTY = "user.home"
    private const val MAC_CACHE_PATH = "Library/Caches"
    private const val LINUX_CACHE_PATH = ".cache"
    private const val XDG_CACHE_HOME = "XDG_CACHE_HOME"
    private const val WINDOWS_LOCAL_DATA_PATH = "AppData/Local"
    private const val WINDOWS_LOCAL_DATA = "LOCALAPPDATA"
    private const val WINDOWS_CACHE_FOLDER = "Cache"
    private const val STORE_DIRECTORY = "pulsios"

    fun cache(applicationName: String): File = File(
        applicationCache(
            operatingSystem = DesktopOperatingSystem.current,
            userHome = System.getProperty(USER_HOME_PROPERTY),
            variable = System::getenv,
            applicationName = applicationName,
        ),
        STORE_DIRECTORY,
    ).apply { mkdirs() }

    fun applicationCache(
        operatingSystem: DesktopOperatingSystem,
        userHome: String,
        variable: (String) -> String?,
        applicationName: String,
    ): File = when (operatingSystem) {
        DesktopOperatingSystem.LINUX ->
            File(absolute(variable(XDG_CACHE_HOME)) ?: File(userHome, LINUX_CACHE_PATH), applicationName)

        DesktopOperatingSystem.WINDOWS -> File(
            File(absolute(variable(WINDOWS_LOCAL_DATA)) ?: File(userHome, WINDOWS_LOCAL_DATA_PATH), applicationName),
            WINDOWS_CACHE_FOLDER,
        )

        DesktopOperatingSystem.MAC_OS, DesktopOperatingSystem.OTHER ->
            File(File(userHome, MAC_CACHE_PATH), applicationName)
    }

    private fun absolute(path: String?): File? = path?.let(::File)?.takeIf { it.isAbsolute }
}
