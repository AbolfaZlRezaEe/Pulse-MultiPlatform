package org.abolestan.pulsios.query.filter

import kotlinx.serialization.Serializable

@Serializable
internal data class StringOptions(
    val kind: MatchKind = MatchKind.TEXT,
    val rule: MatchRule = MatchRule.CONTAINS,
    val isCaseSensitive: Boolean = false,
)
