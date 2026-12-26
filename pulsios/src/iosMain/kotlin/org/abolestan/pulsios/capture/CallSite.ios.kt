@file:OptIn(ExperimentalNativeApi::class)

package org.abolestan.pulsios.capture

import kotlin.experimental.ExperimentalNativeApi

private val SYMBOL = Regex("""kfun:([^\s(]+)""")
private val SOURCE = Regex("""\(([^()]+\.kt):(\d+):\d+\)\s*$""")
private val COROUTINE = Regex("""\$(\w+)COROUTINE\$\d+$""")
private val LAMBDA = Regex("""^(\w+)\$(\w+)(\$.*)?$""")

internal actual fun sourceLocation(callSite: Throwable): SourceLocation? = callSite.getStackTrace()
    .firstOrNull { frame ->
        "kfun:" in frame && "kfun:kotlin" !in frame && INSPECTOR_CLASS !in frame &&
            CallSiteFilter.ignoredPackages.none { it in frame }
    }
    ?.let(::frameLocation)

internal fun frameLocation(frame: String): SourceLocation {
    val source = SOURCE.find(frame)
    return SourceLocation(
        file = source?.groupValues?.get(1)?.substringAfterLast('/').orEmpty(),
        function = functionName(SYMBOL.find(frame)?.groupValues?.get(1).orEmpty()),
        line = source?.groupValues?.get(2)?.toIntOrNull() ?: 0,
    )
}

private fun functionName(symbol: String): String {
    val path = symbol.removeSuffix("#internal").substringBefore("__at__")
    val method = path.substringAfterLast(if ('#' in path) '#' else '.')
    val owner = path.dropLast(method.length + 1)
    val coroutine = COROUTINE.find(owner)
    if (coroutine != null) {
        return joined(owner.substring(0, coroutine.range.first).trimEnd('.'), coroutine.groupValues[1])
    }
    return joined(owner, method.substringBefore('$'))
}

private fun joined(
    owner: String,
    method: String,
): String {
    val name = owner.substringAfterLast('.')
    val lambda = LAMBDA.find(name) ?: return listOf(name, method).filter { it.isNotEmpty() }.joinToString(".")
    return "${lambda.groupValues[1]}.${lambda.groupValues[2]}"
}
