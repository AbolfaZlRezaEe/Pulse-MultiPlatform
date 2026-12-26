package org.abolestan.pulsios.display

/**
 * The main text of a row. It shows [customText] if set, else the task type if [isTaskDescriptionShown], else the URL
 * parts in [components].
 */
data class ContentSettings(
    val fontSize: Int = 16,
    val lineLimit: Int = 3,
    val isTaskDescriptionShown: Boolean = false,
    val isMethodShown: Boolean = true,
    val components: Set<UrlComponent> = setOf(UrlComponent.PATH),
    val isMonospaced: Boolean = false,
    val customText: String? = null,
)
