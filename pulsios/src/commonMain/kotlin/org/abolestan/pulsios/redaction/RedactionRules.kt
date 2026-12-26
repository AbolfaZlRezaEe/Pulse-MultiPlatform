package org.abolestan.pulsios.redaction

class RedactionRules(
    val headers: Set<String> = emptySet(),
    val fields: Set<String> = emptySet(),
    val patterns: List<Regex> = emptyList(),
    val builtInHeaders: Boolean = true,
    val builtInFields: Boolean = true,
    val builtInPatterns: Boolean = true,
)
