package org.abolestan.pulsios.link

import kotlin.uuid.Uuid

internal class LinkStorage(
    private val vault: PairingVault,
) {
    fun load(): LinkSettings {
        val saved = runCatching {
            vault.read()?.let { ViewerProtocol.json.decodeFromString(LinkSettings.serializer(), it.decodeToString()) }
        }.getOrNull() ?: LinkSettings()
        if (saved.deviceId.isNotEmpty()) return saved
        return saved.copy(deviceId = Uuid.random().toString()).also(::save)
    }

    fun save(settings: LinkSettings) {
        runCatching {
            vault.write(ViewerProtocol.json.encodeToString(LinkSettings.serializer(), settings).encodeToByteArray())
        }
    }
}
