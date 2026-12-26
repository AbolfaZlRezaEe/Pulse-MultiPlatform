package org.abolestan.pulsios.format

internal fun requestCookies(headers: Map<String, String>): List<Cookie> =
    header(headers, "cookie")
        ?.split(';')
        ?.filter { '=' in it }
        ?.map { Cookie(it.substringBefore('=').trim(), it.substringAfter('=').trim()) }
        ?.sortedBy { it.name }
        .orEmpty()

internal fun responseCookies(headers: Map<String, String>): List<Cookie> =
    header(headers, "set-cookie")
        ?.split(Regex(""",(?=\s*[^;,=\s]+=)|\n"""))
        ?.mapNotNull(::parseSetCookie)
        ?.sortedBy { it.name }
        .orEmpty()

private fun header(
    headers: Map<String, String>,
    name: String,
): String? = headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

private fun parseSetCookie(line: String): Cookie? {
    val parts = line.split(';').map { it.trim() }
    val first = parts.first()
    if ('=' !in first) {
        return if (first.isEmpty()) null else Cookie(first, "")
    }
    val attributes = parts.drop(1).associate {
        it.substringBefore('=').lowercase() to it.substringAfter('=', "")
    }
    return Cookie(
        name = first.substringBefore('='),
        value = first.substringAfter('='),
        domain = attributes["domain"].orEmpty(),
        path = attributes["path"].orEmpty(),
        expires = attributes["expires"].orEmpty(),
        isSecure = "secure" in attributes,
        isHttpOnly = "httponly" in attributes,
    )
}
