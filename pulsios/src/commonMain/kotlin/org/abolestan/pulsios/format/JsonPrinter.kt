package org.abolestan.pulsios.format

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.abolestan.pulsios.model.DecodingErrorKind
import org.abolestan.pulsios.model.DecodingErrorRecord

internal class JsonPrinter(private val decodingError: DecodingErrorRecord? = null) {
    private companion object {
        const val INDENT = "  "
    }

    private val output = StringBuilder()
    private val spans = SpanList()
    private val indents = mutableListOf<String>()
    private val path = mutableListOf<String>()
    private val errorPath = decodingError?.path?.map { it.name }
    private var isError = false

    fun print(element: JsonElement): StyledContent {
        writeMarked(element, 0)
        return StyledContent(
            text = output.toString(),
            spans = spans,
            isFoldable = true,
        )
    }

    private fun indent(depth: Int): String {
        while (indents.size <= depth) indents += INDENT.repeat(indents.size)
        return indents[depth]
    }

    private fun append(
        text: String,
        kind: TokenKind,
    ) {
        val start = output.length
        output.append(text)
        spans.add(start, output.length, if (isError) TokenKind.ERROR else kind)
    }

    private fun writeChild(
        name: String,
        element: JsonElement,
        depth: Int,
    ) {
        if (errorPath == null) return write(element, depth)
        path += name
        writeMarked(element, depth)
        path.removeAt(path.lastIndex)
    }

    private fun writeMarked(
        element: JsonElement,
        depth: Int,
    ) {
        val isMarked = path == errorPath && !(isMissingKey() && element is JsonObject)
        if (isMarked) isError = true
        write(element, depth)
        if (isMarked) isError = false
    }

    private fun isMissingKey(): Boolean = decodingError?.kind == DecodingErrorKind.KEY_NOT_FOUND

    private fun write(
        element: JsonElement,
        depth: Int,
    ) {
        when (element) {
            is JsonObject -> writeObject(element, depth)
            is JsonArray -> writeArray(element, depth)
            JsonNull -> append("null", TokenKind.KEYWORD)
            is JsonPrimitive -> writePrimitive(element)
        }
    }

    private fun writeObject(
        element: JsonObject,
        depth: Int,
    ) {
        append("{", TokenKind.PUNCTUATION)
        val keys = element.keys.sorted()
        keys.forEachIndexed { index, key ->
            output.append('\n').append(indent(depth + 1))
            val isMarked = index == 0 && isMissingKey() && path == errorPath
            append(JsonPrimitive(key).toString(), if (isMarked) TokenKind.ERROR else TokenKind.KEY)
            append(": ", TokenKind.PUNCTUATION)
            writeChild(key, element.getValue(key), depth + 1)
            if (index < keys.lastIndex) append(",", TokenKind.PUNCTUATION)
        }
        if (keys.isNotEmpty()) output.append('\n').append(indent(depth))
        append("}", TokenKind.PUNCTUATION)
    }

    private fun writeArray(
        element: JsonArray,
        depth: Int,
    ) {
        val isInline = element.all { it is JsonPrimitive }
        append("[", TokenKind.PUNCTUATION)
        element.forEachIndexed { index, item ->
            if (!isInline) output.append('\n').append(indent(depth + 1))
            writeChild(index.toString(), item, depth + 1)
            if (index < element.lastIndex) append(if (isInline) ", " else ",", TokenKind.PUNCTUATION)
        }
        if (!isInline) output.append('\n').append(indent(depth))
        append("]", TokenKind.PUNCTUATION)
    }

    private fun writePrimitive(element: JsonPrimitive) {
        val kind = when {
            element.isString -> TokenKind.STRING
            element.content == "true" || element.content == "false" -> TokenKind.KEYWORD
            else -> TokenKind.NUMBER
        }
        append(element.toString(), kind)
    }
}
