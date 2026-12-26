package org.abolestan.pulsios.redaction

import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import kotlin.concurrent.Volatile

internal class Redactor(
    private val sensitiveHeaders: SensitiveNames = SensitiveNames(SENSITIVE_HEADERS),
    private val sensitiveFields: SensitiveNames = SensitiveNames(SENSITIVE_FIELDS),
) {
    companion object {
        const val PRIVATE_VALUE = "<private>"
        const val PRIVATE_QUERY_VALUE = "private"

        val SENSITIVE_HEADERS = setOf(
            "authorization",
            "proxy-authorization",
            "cookie",
            "set-cookie",
            "x-api-key",
            "x-auth-token",
            "x-access-token",
        )

        val SENSITIVE_FIELDS = setOf(
            "token",
            "code",
            "otp",
            "otp_code",
            "sms_code",
            "verification_code",
            "password",
            "secret",
            "phone",
            "phone_number",
            "mobile",
            "mobile_number",
            "email",
            "national_code",
            "national_id",
            "card_number",
        )
    }

    @Volatile
    private var engine = engine(RedactionRules())

    var rules: RedactionRules
        get() = engine.rules
        set(value) {
            engine = engine(value)
        }

    fun url(url: String): String = engine.url(url)

    fun headers(headers: Map<String, String>): Map<String, String> = engine.headers(headers)

    fun request(request: RequestRecord): RequestRecord = engine.request(request)

    fun response(response: ResponseRecord): ResponseRecord = engine.response(response)

    fun body(
        data: ByteArray,
        contentType: String?,
    ): ByteArray = engine.body(
        data = data,
        contentType = contentType,
    )

    fun text(text: String): String = engine.text(text)

    fun metadata(values: Map<String, String>): Map<String, String> = engine.metadata(values)

    private fun engine(rules: RedactionRules): RedactionEngine = RedactionEngine(
        rules = rules,
        builtInHeaders = sensitiveHeaders,
        builtInFields = sensitiveFields,
    )
}
