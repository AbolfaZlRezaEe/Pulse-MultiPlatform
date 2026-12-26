package org.abolestan.pulsios.link

import org.abolestan.pulsios.platform.DesktopOperatingSystem
import org.abolestan.pulsios.platform.InspectorPlatform
import org.abolestan.pulsios.remote.DesktopRemoteTransport

internal actual fun createLinkEnvironment(platform: InspectorPlatform): LinkEnvironment = LinkEnvironment(
    transport = DesktopRemoteTransport("${ViewerProtocol.SERVICE_TYPE}.local."),
    vault = DesktopPairingVault(platform.rootDirectory.toFile()),
    platformName = when (DesktopOperatingSystem.current) {
        DesktopOperatingSystem.MAC_OS -> "macOS"
        DesktopOperatingSystem.WINDOWS -> "Windows"
        DesktopOperatingSystem.LINUX -> "Linux"
        DesktopOperatingSystem.OTHER -> "Desktop"
    },
    addresses = listOf("127.0.0.1"),
)
