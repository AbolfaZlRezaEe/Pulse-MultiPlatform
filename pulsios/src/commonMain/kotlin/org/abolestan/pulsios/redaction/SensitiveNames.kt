package org.abolestan.pulsios.redaction

internal class SensitiveNames private constructor(
    private val exact: Array<List<String>>,
    private val endings: Array<List<String>>,
    val maxLength: Int,
) {
    companion object {
        private const val ASCII = 128
        private const val SKIPPED = "_-"

        val SUFFIXES = setOf(
            "token",
            "password",
            "passcode",
            "secret",
            "otp",
            "phone",
            "phonenumber",
            "mobile",
            "mobilenumber",
            "apikey",
            "jwt",
        )

        private fun byLastCharacter(names: Set<String>): Array<List<String>> {
            val normalized = names.map { name -> name.filter { it !in SKIPPED }.lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
            return Array(ASCII + 1) { code -> normalized.filter { minOf(it.last().code, ASCII) == code } }
        }
    }

    constructor(
        names: Set<String>,
        suffixes: Set<String> = SUFFIXES,
    ) : this(
        exact = byLastCharacter(names),
        endings = byLastCharacter(suffixes),
        maxLength = ((names + suffixes).maxOfOrNull { it.length } ?: 0) * 2,
    )

    internal operator fun plus(other: SensitiveNames): SensitiveNames = SensitiveNames(
        exact = Array(exact.size) { exact[it] + other.exact[it] },
        endings = Array(endings.size) { endings[it] + other.endings[it] },
        maxLength = maxOf(maxLength, other.maxLength),
    )

    fun matches(name: String): Boolean = matches(name, 0, name.length)

    fun matches(
        text: String,
        start: Int,
        end: Int,
    ): Boolean {
        val last = lastCharacter(text, start, end)
        if (last < 0) return false
        return exact[last].any { remaining(it, text, start, end) == start } ||
            endings[last].any { isEnding(it, text, start, end) }
    }

    private fun isEnding(
        name: String,
        text: String,
        start: Int,
        end: Int,
    ): Boolean {
        val rest = remaining(name, text, start, end)
        return when {
            rest < 0 -> false
            rest == start -> true
            text[rest - 1] in SKIPPED -> true
            else -> text[rest].isUpperCase() && !text[rest - 1].isUpperCase()
        }
    }

    private fun remaining(
        name: String,
        text: String,
        start: Int,
        end: Int,
    ): Int {
        var index = end
        var position = name.length
        while (position > 0) {
            if (index == start) return -1
            val character = text[--index]
            if (character in SKIPPED) continue
            if (character.lowercaseChar() != name[--position]) return -1
        }
        return index
    }

    private fun lastCharacter(
        text: String,
        start: Int,
        end: Int,
    ): Int {
        var index = end - 1
        while (index >= start && text[index] in SKIPPED) index--
        return if (index < start) -1 else minOf(text[index].lowercaseChar().code, ASCII)
    }
}
