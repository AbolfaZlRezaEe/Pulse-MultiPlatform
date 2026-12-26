package org.abolestan.pulsios.capture

private val GENERATED_METHODS = setOf("invoke", "invokeSuspend", "resumeWith", "run")

internal actual fun sourceLocation(callSite: Throwable): SourceLocation? {
    val frame = callSite.stackTrace.firstOrNull {
        !it.className.startsWith(INSPECTOR_CLASS) &&
            CallSiteFilter.ignoredPackages.none(it.className::startsWith)
    } ?: return null
    val names = frame.className.substringAfterLast('.').split('$')
    val method = if (frame.methodName in GENERATED_METHODS) {
        names.drop(1).firstOrNull { name -> name.firstOrNull()?.isLetter() == true } ?: frame.methodName
    } else {
        frame.methodName
    }
    return SourceLocation(
        file = frame.fileName.orEmpty(),
        function = "${names.first()}.$method",
        line = frame.lineNumber.coerceAtLeast(0),
    )
}
