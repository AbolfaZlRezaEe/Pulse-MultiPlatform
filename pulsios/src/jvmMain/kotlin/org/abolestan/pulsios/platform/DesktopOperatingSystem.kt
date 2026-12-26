package org.abolestan.pulsios.platform

internal enum class DesktopOperatingSystem {
    MAC_OS,
    LINUX,
    WINDOWS,
    OTHER;

    companion object {
        private const val OS_NAME_PROPERTY = "os.name"
        private const val MAC_OS_NAME_PREFIX = "Mac"
        private const val LINUX_NAME_PREFIX = "Linux"
        private const val WINDOWS_NAME_PREFIX = "Windows"

        val current: DesktopOperatingSystem by lazy { fromName(System.getProperty(OS_NAME_PROPERTY).orEmpty()) }

        fun fromName(name: String): DesktopOperatingSystem = when {
            name.startsWith(MAC_OS_NAME_PREFIX) -> MAC_OS
            name.startsWith(LINUX_NAME_PREFIX) -> LINUX
            name.startsWith(WINDOWS_NAME_PREFIX) -> WINDOWS
            else -> OTHER
        }
    }
}
