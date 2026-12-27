package org.abolestan.pulsios.platform

internal object DefaultApplicationName {
    private const val PACKAGED_APP_PATH = "jpackage.app-path"
    private const val LAUNCH_COMMAND = "sun.java.command"
    private const val JAR_SUFFIX = ".jar"
    private const val EXECUTABLE_SUFFIX = ".exe"
    private const val MAIN_CLASS_SUFFIX = "Kt"
    private const val FALLBACK = "Pulsios"
    private val forbidden = Regex("[^\\p{L}\\p{N}._ ()+-]")

    fun current(): String = from(
        packagedPath = System.getProperty(PACKAGED_APP_PATH),
        command = System.getProperty(LAUNCH_COMMAND),
    )

    fun from(
        packagedPath: String?,
        command: String?,
    ): String {
        val packaged = packagedPath?.let { fileName(it).removeSuffix(EXECUTABLE_SUFFIX) }
        val name = packaged?.takeIf { it.isNotBlank() } ?: launched(command.orEmpty())
        return name.replace(forbidden, "_").trim(' ', '.').ifEmpty { FALLBACK }
    }

    private fun launched(command: String): String {
        val jarEnd = command.indexOf(JAR_SUFFIX)
        if (jarEnd >= 0) return fileName(command.substring(0, jarEnd))
        return command.substringBefore(' ').substringAfterLast('/').removeSuffix(MAIN_CLASS_SUFFIX)
    }

    private fun fileName(path: String): String = path.substringAfterLast('/').substringAfterLast('\\')
}
