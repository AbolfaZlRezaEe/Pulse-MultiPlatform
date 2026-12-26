package org.abolestan.pulsios.format

internal class TextIndex(val content: StyledContent) {
    private companion object {
        const val CHUNK = 1000
        const val INITIAL_CAPACITY = 256
        const val NO_REGION = -1
    }

    private var starts = IntArray(INITIAL_CAPACITY)
    private var ends = IntArray(INITIAL_CAPACITY)
    var lineCount = 0
        private set
    private val firstSpans: IntArray
    private val regionEnds: IntArray

    init {
        indexLines()
        firstSpans = indexSpans()
        regionEnds = if (content.isFoldable) indexRegions() else IntArray(0)
    }

    fun start(line: Int): Int = starts[line]

    fun line(line: Int): String = content.text.substring(starts[line], ends[line])

    fun regionEnd(line: Int): Int? = regionEnds.getOrNull(line)?.takeIf { it != NO_REGION }

    fun forEachSpan(
        line: Int,
        action: (start: Int, end: Int, kind: TokenKind) -> Unit,
    ) {
        val lineStart = starts[line]
        val lineEnd = ends[line]
        var index = firstSpans[line]
        while (index < content.spans.size && content.spans.start(index) < lineEnd) {
            val start = maxOf(content.spans.start(index), lineStart)
            val end = minOf(content.spans.end(index), lineEnd)
            if (end > start) action(start - lineStart, end - lineStart, content.spans.kind(index))
            index++
        }
    }

    fun visibleLines(collapsed: Set<Int>): IntArray {
        if (collapsed.isEmpty()) return IntArray(lineCount) { it }
        val result = IntArray(lineCount)
        var count = 0
        var line = 0
        while (line < lineCount) {
            result[count++] = line
            line = if (line in collapsed) (regionEnd(line) ?: line) + 1 else line + 1
        }
        return result.copyOf(count)
    }

    private fun indexLines() {
        val text = content.text
        var start = 0
        while (start <= text.length) {
            val newline = text.indexOf('\n', start).takeIf { it >= 0 } ?: text.length
            var offset = start
            while (newline - offset > CHUNK) {
                addLine(offset, offset + CHUNK)
                offset += CHUNK
            }
            addLine(offset, newline)
            start = newline + 1
        }
    }

    private fun addLine(
        start: Int,
        end: Int,
    ) {
        if (lineCount == starts.size) {
            starts = starts.copyOf(lineCount * 2)
            ends = ends.copyOf(lineCount * 2)
        }
        starts[lineCount] = start
        ends[lineCount] = end
        lineCount++
    }

    private fun indexSpans(): IntArray {
        val spans = content.spans
        val result = IntArray(lineCount)
        var span = 0
        for (line in 0 until lineCount) {
            while (span < spans.size && spans.end(span) <= starts[line]) span++
            result[line] = span
        }
        return result
    }

    private fun indexRegions(): IntArray {
        val result = IntArray(lineCount) { NO_REGION }
        var open = IntArray(INITIAL_CAPACITY)
        var depth = 0
        for (line in 0 until lineCount) {
            var first = starts[line]
            while (first < ends[line] && content.text[first] == ' ') first++
            if (first == ends[line]) continue
            val opening = content.text[first]
            if ((opening == '}' || opening == ']') && depth > 0) result[open[--depth]] = line
            val last = content.text[ends[line] - 1]
            if (last == '{' || last == '[') {
                if (depth == open.size) open = open.copyOf(depth * 2)
                open[depth++] = line
            }
        }
        return result
    }
}
