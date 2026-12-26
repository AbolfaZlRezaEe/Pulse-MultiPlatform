package org.abolestan.pulsios.remote

import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import kotlin.uuid.Uuid

/** Reads and writes [RemoteSettings] in a directory. */
internal class RemoteSettingsStorage(
    private val fileSystem: FileSystem,
    private val directory: Path,
) {
    private companion object {
        const val FILE_NAME = "remote.json"
    }

    private val json = Json { ignoreUnknownKeys = true }

    fun load(): RemoteSettings {
        val saved = runCatching {
            json.decodeFromString(
                RemoteSettings.serializer(),
                fileSystem.read(directory / FILE_NAME) { readUtf8() },
            )
        }.getOrDefault(RemoteSettings())
        return if (saved.deviceId.isEmpty()) saved.copy(deviceId = Uuid.random().toString()) else saved
    }

    fun save(settings: RemoteSettings) {
        runCatching {
            fileSystem.createDirectories(directory)
            fileSystem.write(directory / FILE_NAME) {
                writeUtf8(json.encodeToString(RemoteSettings.serializer(), settings))
            }
        }
    }
}
