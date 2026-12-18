/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway

/**
 * Marks API that only Gradeway itself may call. It is public because other Gradeway modules need it, but it can
 * change or disappear in any release.
 */
@RequiresOptIn(
    message = "This is internal to Gradeway and can change at any time.",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.FUNCTION)
annotation class InternalGradewayApi
