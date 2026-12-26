package org.abolestan.pulsios

import org.abolestan.pulsios.format.TokenKind
import org.abolestan.pulsios.format.formatBody
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class BodyFormatterTest {
    private companion object {
        const val HTML_TYPE = "text/html"
        const val MARKUP = """<a href="x" id='y' disabled>text</a><!-- note -->"""
        const val UNQUOTED = "<a href=x>"
    }

    private fun styled(markup: String): List<Pair<String, TokenKind>> {
        val content = formatBody(markup.encodeToByteArray(), HTML_TYPE)
        return content.spans.map { content.text.substring(it.start, it.end) to it.kind }
    }

    @Test
    fun `html markup outcome should style tags attributes strings and comments`() {
        val spans = styled(MARKUP)

        assertContains(spans, "href" to TokenKind.ATTRIBUTE)
        assertContains(spans, "id" to TokenKind.ATTRIBUTE)
        assertContains(spans, "\"x\"" to TokenKind.STRING)
        assertContains(spans, "'y'" to TokenKind.STRING)
        assertContains(spans, "<!-- note -->" to TokenKind.SECONDARY)
        assertContains(spans, "<a" to TokenKind.TAG)
    }

    @Test
    fun `unquoted attribute outcome should style the name without a string span`() {
        val spans = styled(UNQUOTED)

        assertContains(spans, "href" to TokenKind.ATTRIBUTE)
        assertEquals(emptyList(), spans.filter { it.second == TokenKind.STRING })
    }
}
