package org.abolestan.pulsios

import org.abolestan.pulsios.redaction.Redactor
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

class RedactorTest {
    private val redactor = Redactor()

    @Test
    fun `headers outcome should hide sensitive values ignoring case`() {
        val result = redactor.headers(mapOf("authorization" to "Bearer abc", "COOKIE" to "a=b", "Accept" to "json"))

        assertEquals("<private>", result["authorization"])
        assertEquals("<private>", result["COOKIE"])
        assertEquals("json", result["Accept"])
    }

    @Test
    fun `url outcome should hide sensitive query items only`() {
        val result = redactor.url("https://example.com/api/auth/login?token=secret&page=1&Phone=5550100000#top")

        assertEquals("https://example.com/api/auth/login?token=private&page=1&Phone=private#top", result)
    }

    @Test
    fun `body outcome should hide nested json fields and keep others`() {
        val body = """{"phone":"5550100000","otp":"12345","name":"Alex","list":[{"access_token":"t"}]}"""

        val result = redactor.body(body.encodeToByteArray(), "application/json").decodeToString()

        assertContains(result, "\"name\":\"Alex\"")
        assertContains(result, "\"phone\":\"<private>\"")
        assertFalse("5550100000" in result)
        assertFalse("12345" in result)
        assertFalse("\"t\"" in result)
    }

    @Test
    fun `body outcome should hide jwt fields with a prefix`() {
        val body = """{"discount_jwt":"eyJhbGciOi.payload.sig","name":"Alex"}"""

        val result = redactor.body(body.encodeToByteArray(), "application/json").decodeToString()

        assertEquals("""{"discount_jwt":"<private>","name":"Alex"}""", result)
    }

    @Test
    fun `body outcome should hide form fields`() {
        val result = redactor
            .body("password=hunter2&name=a".encodeToByteArray(), "application/x-www-form-urlencoded")
            .decodeToString()

        assertEquals("password=<private>&name=a", result)
    }

    @Test
    fun `body outcome should hide fields of a truncated stream`() {
        val result = redactor.body("data: {\"token\":\"abc".encodeToByteArray(), "text/event-stream").decodeToString()

        assertFalse("abc" in result)
    }

    @Test
    fun `text outcome should hide sensitive header lines and urls`() {
        val result = redactor.text("-> Authorization: Bearer abc\nGET https://a.b/c?code=42")

        assertFalse("abc" in result)
        assertFalse("42" in result)
    }

    @Test
    fun `body outcome should hide every value shape`() {
        val body = """{"token" : {"a":["secret",1]},"code":12.5e-3,"phone":null,"otp":"a\\\"secret","mobile":["secret"],"page":1}"""

        val result = redactor.body(body.encodeToByteArray(), "application/json").decodeToString()

        assertEquals(
            """{"token" : "<private>","code":"<private>","phone":"<private>","otp":"<private>",""" +
                """"mobile":"<private>","page":1}""",
            result,
        )
    }

    @Test
    fun `body outcome should hide fields of json inside a json string`() {
        val body = """{"data":"{\"token\":\"secret\",\"name\":\"visible\"}","page":1}"""

        val result = redactor.body(body.encodeToByteArray(), "application/json").decodeToString()

        assertEquals("""{"data":"{\"token\":\"<private>\",\"name\":\"visible\"}","page":1}""", result)
    }

    @Test
    fun `body outcome should hide unicode escaped keys and keep utf8 text`() {
        val key = "\\u0074oken"
        val body = "{\"$key\":\"secret\",\"name\":\"سلام\"}"

        val result = redactor.body(body.encodeToByteArray(), "application/json").decodeToString()

        assertEquals("{\"$key\":\"<private>\",\"name\":\"سلام\"}", result)
    }

    @Test
    fun `body outcome should hide a very long value`() {
        val body = "{\"token\":\"" + "a\\n".repeat(200_000) + "\",\"page\":1}"

        val result = redactor.body(body.encodeToByteArray(), "application/json").decodeToString()

        assertEquals("{\"token\":\"<private>\",\"page\":1}", result)
    }

    @Test
    fun `body outcome should hide multipart fields next to binary parts`() {
        val file = byteArrayOf(-1, 0, -2, 13, 10)
        val body = "--b\r\nContent-Disposition: form-data; name=\"phone\"\r\n\r\n5550\r\n--b\r\n".encodeToByteArray() +
            "Content-Disposition: form-data; name=\"file\"\r\n\r\n".encodeToByteArray() + file +
            "--b--\r\n".encodeToByteArray()

        val result = redactor.body(body, "multipart/form-data; boundary=b")
        val text = result.toString(Charsets.ISO_8859_1)

        assertFalse("5550" in text)
        assertContains(text, file.toString(Charsets.ISO_8859_1))
    }

    @Test
    fun `body outcome should hide query items inside json text`() {
        val body = """{"url":"https://a.b/c?token=secret&page=1","next":"https:\/\/a.b\/d?page=2\u0026token=secret","rel":"/e?phone=5550\nend"}"""

        val result = redactor.body(body.encodeToByteArray(), "application/json").decodeToString()

        assertEquals(
            """{"url":"https://a.b/c?token=private&page=1","next":"https:\/\/a.b\/d?page=2\u0026token=private","rel":"/e?phone=private\nend"}""",
            result,
        )
    }

    @Test
    fun `headers outcome should hide sensitive query items in redirect urls`() {
        val result = redactor.headers(
            mapOf("Location" to "/login?token=secret&page=1", "Content-Location" to "https://a.b/c#access_token=secret"),
        )

        assertEquals("/login?token=private&page=1", result["Location"])
        assertEquals("https://a.b/c#access_token=private", result["Content-Location"])
    }

    @Test
    fun `body outcome should keep a body without sensitive fields untouched`() {
        val body = """{"title":"token","value":"code: 1"}""".encodeToByteArray()

        assertSame(body, redactor.body(body, "application/json"))
    }

    @Test
    fun `url fragment outcome should hide sensitive items after the hash`() {
        val result = redactor.url("https://a.b/cb#access_token=abc&state=1")

        assertEquals("https://a.b/cb#access_token=private&state=1", result)
    }

    @Test
    fun `body outcome should hide json fields inside a multipart part`() {
        val body = "--b\r\nContent-Disposition: form-data; name=\"payload\"\r\n\r\n{\"password\":\"hunter2\"}\r\n--b--\r\n"

        val result = redactor.body(body.encodeToByteArray(), "multipart/form-data; boundary=b").decodeToString()

        assertContains(result, "{\"password\":\"<private>\"}")
        assertFalse("hunter2" in result)
    }
}
