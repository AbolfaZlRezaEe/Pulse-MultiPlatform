package org.abolestan.pulsios.display

data class HeaderSettings(
    val fontSize: Int = 13,
    val lineLimit: Int = 1,
    val fields: List<TaskField> = listOf(TaskField.ResponseSize, TaskField.Duration),
)
