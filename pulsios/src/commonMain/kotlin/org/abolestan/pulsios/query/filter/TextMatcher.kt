package org.abolestan.pulsios.query.filter

internal class TextMatcher(
    term: String,
    private val options: StringOptions = StringOptions(),
) {
    private val regexOptions = if (options.isCaseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
    private val patterns: List<Regex>
    val isValid: Boolean

    init {
        val built = runCatching { build(term) }.getOrNull()
        isValid = built != null
        patterns = built.orEmpty()
    }

    private fun build(term: String): List<Regex> {
        if (term.isEmpty()) return emptyList()
        return when (options.kind) {
            MatchKind.TEXT -> listOf(anchored(Regex.escape(term)))
            MatchKind.WORDS -> term.split(' ').filter { it.isNotEmpty() }.map { anchored(Regex.escape(it)) }
            MatchKind.WILDCARD -> listOf(anchored(wildcard(term)))
            MatchKind.REGEX -> listOf(Regex(term, regexOptions))
        }
    }

    private fun wildcard(term: String): String = term.map {
        when (it) {
            '*' -> ".*"
            '?' -> "."
            else -> Regex.escape(it.toString())
        }
    }.joinToString("")

    private fun anchored(pattern: String): Regex {
        val source = when (options.rule) {
            MatchRule.CONTAINS -> pattern
            MatchRule.MATCHES -> "^(?:$pattern)$"
            MatchRule.BEGINS -> "^(?:$pattern)"
            MatchRule.ENDS -> "(?:$pattern)$"
            MatchRule.WORD -> "(?<![A-Za-z0-9_])(?:$pattern)(?![A-Za-z0-9_])"
        }
        return Regex(source, regexOptions)
    }

    fun matches(value: String): Boolean = patterns.isNotEmpty() && patterns.all { it.containsMatchIn(value) }

    fun ranges(
        value: String,
        limit: Int = Int.MAX_VALUE,
    ): List<IntRange> {
        if (!matches(value)) return emptyList()
        return patterns
            .flatMap { pattern -> pattern.findAll(value).take(limit).map { it.range }.toList() }
            .filter { !it.isEmpty() }
            .sortedBy { it.first }
            .take(limit)
    }
}
