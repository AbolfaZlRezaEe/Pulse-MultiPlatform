package org.abolestan.pulsios.format

internal class UrlParts(val url: String) {
    val scheme: String = url.substringBefore("://", "")
    private val afterScheme = if (scheme.isEmpty()) url else url.substringAfter("://")
    private val authority = afterScheme.substring(
        0,
        afterScheme.indexOfAny(charArrayOf('/', '?', '#')).takeIf { it >= 0 } ?: afterScheme.length,
    )
    private val remainder = afterScheme.substring(authority.length)
    private val userInfo = authority.substringBeforeLast('@', "")
    private val hostAndPort = authority.substringAfterLast('@')

    val user: String = userInfo.substringBefore(':')
    val password: String = userInfo.substringAfter(':', "")
    val port: String = if (hostAndPort.endsWith(']')) "" else hostAndPort.substringAfterLast(':', "")
    val host: String = if (port.isEmpty()) hostAndPort else hostAndPort.substringBeforeLast(':')
    val fragment: String = remainder.substringAfter('#', "")
    private val beforeFragment = remainder.substringBefore('#')
    val query: String = beforeFragment.substringAfter('?', "")
    val path: String = beforeFragment.substringBefore('?')

    val queryItems: List<Pair<String, String>>
        get() = query.split('&').filter { it.isNotEmpty() }.map {
            percentDecode(it.substringBefore('=')) to percentDecode(it.substringAfter('=', ""))
        }
}
