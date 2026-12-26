package org.abolestan.pulsios

/**
 * Marks what is public only because the other Pulsios modules use it. It can change or disappear in any release, so apps
 * should not use it.
 */
@RequiresOptIn(
    level = RequiresOptIn.Level.ERROR,
    message = "Internal to Pulsios. It can change or disappear in any release.",
)
@Retention(AnnotationRetention.BINARY)
@Target(
    AnnotationTarget.CLASS,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY,
    AnnotationTarget.CONSTRUCTOR,
)
annotation class InternalPulsiosApi
