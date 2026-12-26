package org.abolestan.pulsios.redaction

/** Redaction rules. Nothing is recorded in `pulsios-noop`, so they are not used. */
class RedactionRules(
    val headers: Set<String> = emptySet(),
    val fields: Set<String> = emptySet(),
    val patterns: List<Regex> = emptyList(),
    val builtInHeaders: Boolean = true,
    val builtInFields: Boolean = true,
    val builtInPatterns: Boolean = true,
)
