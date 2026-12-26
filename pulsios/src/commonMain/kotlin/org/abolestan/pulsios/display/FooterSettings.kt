package org.abolestan.pulsios.display

data class FooterSettings(
    val fontSize: Int = 13,
    val lineLimit: Int = 1,
    val fields: List<TaskField> = listOf(TaskField.Host),
    val additionalFields: List<TaskField> = emptyList(),
    val isMonospaced: Boolean = false,
)
