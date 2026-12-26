package org.abolestan.pulsios.link

import org.abolestan.pulsios.platform.InspectorPlatform
import org.abolestan.pulsios.remote.IosRemoteTransport

internal actual fun createLinkEnvironment(platform: InspectorPlatform): LinkEnvironment = LinkEnvironment(
    transport = IosRemoteTransport(ViewerProtocol.SERVICE_TYPE),
    vault = IosPairingVault(platform.fileSystem, platform.rootDirectory),
    platformName = "iOS",
    addresses = listOf("127.0.0.1"),
)
