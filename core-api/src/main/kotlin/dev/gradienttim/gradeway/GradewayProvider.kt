/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway

/**
 * Holds the currently loaded [Gradeway] instance.
 *
 * Plugins should use [Gradeway.getOrNull] or [Gradeway.getOrThrow] instead of accessing this directly.
 */
object GradewayProvider {
    @Volatile
    private var instance: Gradeway<*>? = null

    /**
     * Returns the currently registered instance.
     *
     * @return The registered instance, or null if Gradeway is not loaded.
     */
    fun getOrNull(): Gradeway<*>? = instance

    /**
     * Makes [gradeway] globally available.
     *
     * @throws IllegalStateException if an instance is already registered.
     */
    @InternalGradewayApi
    fun register(gradeway: Gradeway<*>) {
        check(instance == null) { "Gradeway is already registered." }
        instance = gradeway
    }

    /**
     * Removes the registered instance, if there is one.
     */
    @InternalGradewayApi
    fun unregister() {
        instance = null
    }
}
