package org.abolestan.pulsios.link

import org.abolestan.pulsios.remote.RemoteTransport

internal class LinkEnvironment(
    val transport: RemoteTransport,
    val vault: PairingVault,
    val platformName: String,
    val addresses: List<String>,
)
