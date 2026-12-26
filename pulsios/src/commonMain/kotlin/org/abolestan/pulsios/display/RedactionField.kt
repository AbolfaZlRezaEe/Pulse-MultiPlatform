package org.abolestan.pulsios.display

sealed interface RedactionField {
    data object Url : RedactionField

    data object Host : RedactionField

    data object TaskDescription : RedactionField

    data object Custom : RedactionField

    data class RequestHeader(val name: String) : RedactionField

    data class ResponseHeader(val name: String) : RedactionField
}
