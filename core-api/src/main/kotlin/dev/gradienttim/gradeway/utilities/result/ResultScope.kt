/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.utilities.result

class ResultScope<E> internal constructor() {
    private val signal = FailureSignal()
    private var failure: GradewayResult.Failure<Nothing, E>? = null

    fun fail(error: E): Nothing {
        failure = GradewayResult.Failure(error)
        throw signal
    }

    fun <T> GradewayResult<T, E>.bind(): T = when (this) {
        is GradewayResult.Success -> value
        is GradewayResult.Failure -> fail(error)
    }

    internal fun failureFor(caughtSignal: FailureSignal) =
        failure.takeIf { caughtSignal === signal }
}
