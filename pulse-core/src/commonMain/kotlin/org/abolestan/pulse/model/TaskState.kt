package org.abolestan.pulse.model

import kotlinx.serialization.Serializable

@Serializable
enum class TaskState {
    PENDING,
    SUCCESS,
    FAILURE,
}
