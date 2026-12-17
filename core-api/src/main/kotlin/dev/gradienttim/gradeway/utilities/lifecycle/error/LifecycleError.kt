/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.utilities.lifecycle.error

sealed interface LifecycleError {
    /**
     * Returns the throwable describing the cause of this lifecycle error.
     *
     * @return the underlying [Throwable] associated with this error.
     */
    fun cause(): Throwable

    data object AlreadyLoaded : LifecycleError {
        val causeError: Throwable = Throwable("Gradeway is already loaded")

        override fun cause(): Throwable = causeError
    }

    data object AlreadyUnloaded : LifecycleError {
        val causeError: Throwable = Throwable("Gradeway is already unloaded")

        override fun cause(): Throwable = causeError
    }

    data object NotLoaded : LifecycleError {
        val causeError: Throwable = Throwable("Gradeway is not loaded")

        override fun cause(): Throwable = causeError
    }

    data class Unexpected(val throwable: Throwable) : LifecycleError {
        override fun cause(): Throwable = throwable
    }
}
