package org.abolestan.pulsios

import org.abolestan.pulsios.redaction.RedactionRules
import org.abolestan.pulsios.redaction.Redactor
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class RedactionRulesTest {
    private val redactor = Redactor()

    @Test
    fun `added names outcome should be hidden in every input`() {
        redactor.rules = RedactionRules(
            headers = setOf("X-Device-Id"),
            fields = setOf("iban", "کدملی"),
        )

        assertEquals("<private>", redactor.headers(mapOf("x-device-id" to "abc"))["x-device-id"])
        assertEquals("<private>", redactor.headers(mapOf("Cookie" to "a=b"))["Cookie"])
        assertEquals("https://a.b/c?IBAN=private", redactor.url("https://a.b/c?IBAN=IR12"))
        assertEquals(
            """{"iban":"<private>","کد":1}""",
            redactor.body("""{"iban":"IR12","کد":1}""".encodeToByteArray(), "application/json").decodeToString(),
        )
        assertEquals("iban=<private> x-device-id: <private>", redactor.text("iban=IR12 x-device-id: <private>"))
        assertEquals("X-Device-Id: <private>", redactor.text("X-Device-Id: abc"))
        assertEquals("<private>", redactor.metadata(mapOf("iban" to "IR12"))["iban"])
        assertEquals("<private>", redactor.metadata(mapOf("کدملی" to "1"))["کدملی"])
    }

    @Test
    fun `added patterns outcome should mask text urls headers and utf8 bodies`() {
        redactor.rules = RedactionRules(patterns = listOf(Regex("ORD-\\d+"), Regex("رمز \\d+"), Regex("z*")))

        assertEquals("order <private>", redactor.text("order ORD-12"))
        assertEquals("https://a.b/private", redactor.url("https://a.b/ORD-12"))
        assertEquals("<private>", redactor.headers(mapOf("Accept" to "ORD-12"))["Accept"])
        assertEquals("سلام <private>", redactor.body("سلام رمز 12".encodeToByteArray(), "text/plain").decodeToString())
        assertContentEquals(
            byteArrayOf(-1) + "<private>".encodeToByteArray(),
            redactor.body(byteArrayOf(-1) + "ORD-1".encodeToByteArray(), null),
        )
    }

    @Test
    fun `disabled built ins outcome should keep only the replacements`() {
        redactor.rules = RedactionRules(
            fields = setOf("iban"),
            builtInHeaders = false,
            builtInFields = false,
            builtInPatterns = false,
        )
        val text = "token=abc code=12345 5550100000 a@b.com https://u:p@a.b Bearer xyz Cookie: c"

        assertEquals(text, redactor.text(text))
        assertEquals("abc", redactor.headers(mapOf("Authorization" to "abc"))["Authorization"])
        assertEquals("https://a.b/c?token=1&iban=private", redactor.url("https://a.b/c?token=1&iban=2"))
    }

    @Test
    fun `added code field outcome should hide any code value`() {
        redactor.rules = RedactionRules(fields = setOf("code"))

        assertEquals("code=<private>", redactor.text("code=ab"))
    }

    @Test
    fun `changing rules while redacting outcome should stay consistent`() {
        val writer = thread {
            repeat(500) { redactor.rules = RedactionRules(fields = setOf("iban$it", "iban")) }
        }
        redactor.rules = RedactionRules(fields = setOf("iban"))

        repeat(500) { assertEquals("iban=<private>", redactor.text("iban=IR12")) }
        writer.join()
    }
}
