package org.abolestan.pulsios.query.filter

import kotlinx.serialization.Serializable

@Serializable
data class CustomFilter(
    val id: String,
    val field: CustomField = CustomField.URL,
    val value: String = "",
    val options: StringOptions = StringOptions(),
    val isInverted: Boolean = false,
    val isEnabled: Boolean = true,
    val isFocus: Boolean = false,
)
