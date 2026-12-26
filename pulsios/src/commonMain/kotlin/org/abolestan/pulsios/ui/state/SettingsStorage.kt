package org.abolestan.pulsios.ui.state

import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path

internal class SettingsStorage(
    private val fileSystem: FileSystem,
    private val directory: Path,
) {
    private companion object {
        const val FILE_NAME = "settings.json"
    }

    private val json = Json { ignoreUnknownKeys = true }

    fun load(): ConsoleSettings = runCatching {
        json.decodeFromString(
            ConsoleSettings.serializer(),
            fileSystem.read(directory / FILE_NAME) { readUtf8() },
        )
    }.getOrDefault(ConsoleSettings())

    fun save(settings: ConsoleSettings) {
        runCatching {
            fileSystem.createDirectories(directory)
            fileSystem.write(directory / FILE_NAME) {
                writeUtf8(json.encodeToString(ConsoleSettings.serializer(), settings))
            }
        }
    }
}
