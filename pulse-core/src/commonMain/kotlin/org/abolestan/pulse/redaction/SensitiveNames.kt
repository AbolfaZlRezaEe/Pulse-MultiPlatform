package org.abolestan.pulse.redaction

class SensitiveNames(
    names: Set<String>,
    suffixes: Set<String> = SUFFIXES,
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
    }

    private val exact = byLastCharacter(names)
    private val endings = byLastCharacter(suffixes)

    val maxLength: Int = (names + suffixes).maxOf { it.length } * 2

    fun matches(name: String): Boolean = matches(name, 0, name.length)

    fun matches(
        text: String,
        start: Int,
        end: Int,
    ): Boolean {
        val last = lastCharacter(text, start, end)
        if (last >= ASCII) return false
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
        return if (index < start) ASCII else text[index].lowercaseChar().code
    }

    private fun byLastCharacter(names: Set<String>): Array<List<String>> {
        val normalized = names.map { name -> name.filter { it !in SKIPPED }.lowercase() }.distinct()
        return Array(ASCII) { code -> normalized.filter { it.last().code == code } }
    }
}
