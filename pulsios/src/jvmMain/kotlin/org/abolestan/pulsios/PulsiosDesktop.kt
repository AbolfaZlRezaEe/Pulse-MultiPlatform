package org.abolestan.pulsios

import java.io.File

/**
 * Desktop settings. Set them first in `main`, before anything starts Pulsios; later changes have no effect.
 *
 * ```kotlin
 * fun main() {
 *     PulsiosDesktop.applicationName = "My App"
 *     application { }
 * }
 * ```
 */
object PulsiosDesktop {
    private const val DEFAULT_APPLICATION_NAME = "Pulsios"

    /**
     * The app name shown in sessions, also used for the storage folder. The default storage is
     * `~/Library/Caches/<name>/pulsios` on macOS, `$XDG_CACHE_HOME/<name>/pulsios` (or `~/.cache`) on Linux and
     * `%LOCALAPPDATA%\<name>\Cache\pulsios` on Windows.
     */
    var applicationName: String = DEFAULT_APPLICATION_NAME
    /** Stores sessions in this folder instead of the default one. */
    var directory: File? = null
}
