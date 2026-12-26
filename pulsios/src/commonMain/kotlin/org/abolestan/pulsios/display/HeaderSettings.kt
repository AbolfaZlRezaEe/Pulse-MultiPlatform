package org.abolestan.pulsios.display

/** The first line of a row and the [fields] shown in it. */
data class HeaderSettings(
    val fontSize: Int = 13,
    val lineLimit: Int = 1,
    val fields: List<TaskField> = listOf(TaskField.ResponseSize, TaskField.Duration),
)
