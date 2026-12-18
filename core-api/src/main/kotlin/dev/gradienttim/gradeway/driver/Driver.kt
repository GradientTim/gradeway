/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.driver

import dev.gradienttim.gradeway.Gradeway
import java.net.URLClassLoader

abstract class Driver {
    /**
     * The Gradeway instance this driver belongs to.
     *
     * The driver manager sets it before calling [load], so it cannot be used in the constructor or in property
     * initializers.
     */
    lateinit var gradeway: Gradeway<*>

    lateinit var config: DriverConfig
    var classLoader: URLClassLoader? = null

    open fun load() = Unit
    open fun unload() = Unit

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Driver) return false
        return config == other.config
    }

    override fun hashCode(): Int = config.hashCode()
}
