package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

@Serializable
enum class TaskState {
    PENDING,
    SUCCESS,
    FAILURE,
}
