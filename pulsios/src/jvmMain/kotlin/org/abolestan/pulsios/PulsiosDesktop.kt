package org.abolestan.pulsios

import java.io.File
import org.abolestan.pulsios.platform.DefaultApplicationName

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
    /**
     * The app name shown in sessions and in Pulsios Viewer, also used for the storage folder. It tells apps apart, so
     * give each app its own. By default it is the name of the installed app, the jar or the main class. The default storage is
     * `~/Library/Caches/<name>/pulsios` on macOS, `$XDG_CACHE_HOME/<name>/pulsios` (or `~/.cache`) on Linux and
     * `%LOCALAPPDATA%\<name>\Cache\pulsios` on Windows.
     */
    var applicationName: String = DefaultApplicationName.current()
    /** Stores sessions in this folder instead of the default one. */
    var directory: File? = null
}
