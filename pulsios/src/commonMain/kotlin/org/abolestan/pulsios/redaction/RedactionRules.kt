package org.abolestan.pulsios.redaction

/**
 * Your own rules for hiding sensitive values, set with `Pulsios.redactionRules`. They are added to the built-in ones:
 * common authorization and cookie headers, names such as `password`, `token` or `email` in query strings and bodies,
 * credentials in URLs, and in logs also emails, JWTs and bearer tokens.
 *
 * In bodies, URLs and headers a value is hidden because of its name, so add a pattern for anything else.
 * Names ignore case, `-` and `_`.
 *
 * ```kotlin
 * Pulsios.redactionRules = RedactionRules(
 *     headers = setOf("X-Device-Id"),
 *     fields = setOf("iban"),
 *     patterns = listOf(Regex("ORD-[0-9]+")),
 * )
 * ```
 *
 * @property headers header names whose values are hidden.
 * @property fields query, body and metadata names whose values are hidden. Also matched as `name=value` in log text.
 * @property patterns text matching one of these is masked in URLs, header values, bodies, stream events, logs and crashes.
 * @property builtInHeaders `false` turns the built-in header names off.
 * @property builtInFields `false` turns the built-in field names off.
 * @property builtInPatterns `false` turns the built-in text patterns for logs off.
 */
class RedactionRules(
    val headers: Set<String> = emptySet(),
    val fields: Set<String> = emptySet(),
    val patterns: List<Regex> = emptyList(),
    val builtInHeaders: Boolean = true,
    val builtInFields: Boolean = true,
    val builtInPatterns: Boolean = true,
)
