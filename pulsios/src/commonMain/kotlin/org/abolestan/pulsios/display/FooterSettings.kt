package org.abolestan.pulsios.display

/**
 * The last line of a row. [fields] are joined in one line; [additionalFields] are listed one per line with their names.
 */
data class FooterSettings(
    val fontSize: Int = 13,
    val lineLimit: Int = 1,
    val fields: List<TaskField> = listOf(TaskField.Host),
    val additionalFields: List<TaskField> = emptyList(),
    val isMonospaced: Boolean = false,
)
