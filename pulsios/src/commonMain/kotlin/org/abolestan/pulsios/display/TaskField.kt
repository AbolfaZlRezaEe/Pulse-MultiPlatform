package org.abolestan.pulsios.display

sealed interface TaskField {
    data object Method : TaskField

    data object RequestSize : TaskField

    data object ResponseSize : TaskField

    data object ResponseContentType : TaskField

    data object Duration : TaskField

    data object Host : TaskField

    data object StatusCode : TaskField

    data object TaskType : TaskField

    data object TaskDescription : TaskField

    data class RequestHeader(val name: String) : TaskField

    data class ResponseHeader(val name: String) : TaskField

    data class Url(val components: Set<UrlComponent>) : TaskField

    data class Custom(
        val title: String,
        val value: String,
    ) : TaskField
}
