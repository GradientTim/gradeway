/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.utilities.result

/**
 * Represents the outcome of an operation that can either complete successfully or fail with a typed error.
 *
 * A [Success] result indicates that the operation produced a value. A [Failure] result indicates
 * that the operation did not complete successfully and provides an error describing the failure.
 *
 * This sealed type makes the set of possible outcomes explicit and allows exhaustive handling by
 * callers. Both type parameters are covariant so results with more specific value or error types can
 * be used where broader types are expected.
 *
 * @param T the type of value produced by a successful result.
 * @param E the type of error produced by a failed result.
 */
sealed interface GradewayResult<out T, out E> {
    /**
     * Represents a successful [GradewayResult] containing the produced value.
     *
     * This result variant indicates that an operation completed successfully and did not produce a typed
     * error. The error type [E] is retained for type compatibility with APIs that return
     * [GradewayResult].
     *
     * @param T the type of the successful value.
     * @param E the type of error that the corresponding result type may produce on failure.
     */
    data class Success<out T, out E>(val value: T) : GradewayResult<T, E>

    /**
     * Represents a failed [GradewayResult] containing a typed error.
     *
     * This result variant indicates that an operation did not complete successfully and provides an
     * error value describing the reason for the failure. The success value type [T] is retained for type
     * compatibility with APIs that return [GradewayResult].
     *
     * @param T the type of value that the corresponding result type may produce on success.
     * @param E the type of the failure error.
     */
    data class Failure<out T, out E>(val error: E) : GradewayResult<T, E>
}

/**
 * Performs the given [action] with the successful value if this result is a [GradewayResult.Success].
 *
 * If this result is a [GradewayResult.Failure], the [action] is not invoked. The original result is
 * returned unchanged, allowing further chained result handling.
 *
 * @param T the type of the successful value.
 * @param E the type of the failure error.
 * @param action the operation to perform with the successful value.
 * @return this result unchanged.
 */
inline fun <T, E> GradewayResult<T, E>.onSuccess(action: (T) -> Unit): GradewayResult<T, E> {
    if (this is GradewayResult.Success) action(value)
    return this
}

/**
 * Performs the given [action] with the failure error if this result is a [GradewayResult.Failure].
 *
 * If this result is a [GradewayResult.Success], the [action] is not invoked. The original result is
 * returned unchanged, allowing further chained result handling.
 *
 * @param T the type of the successful value.
 * @param E the type of the failure error.
 * @param action the operation to perform with the failure error.
 * @return this result unchanged.
 */
inline fun <T, E> GradewayResult<T, E>.onFailure(action: (E) -> Unit): GradewayResult<T, E> {
    if (this is GradewayResult.Failure) action(error)
    return this
}

/**
 * Whether this result is a [GradewayResult.Success].
 */
val GradewayResult<*, *>.isSuccess: Boolean
    get() = this is GradewayResult.Success

/**
 * Whether this result is a [GradewayResult.Failure].
 */
val GradewayResult<*, *>.isFailure: Boolean
    get() = this is GradewayResult.Failure

/**
 * Transforms the successful value with [transform], leaving a [GradewayResult.Failure] unchanged.
 *
 * @param T the type of the successful value.
 * @param R the type of the transformed value.
 * @param E the type of the failure error.
 * @param transform converts the successful value.
 * @return a [GradewayResult.Success] containing the transformed value, or a [GradewayResult.Failure]
 * containing the original error.
 */
inline fun <T, R, E> GradewayResult<T, E>.map(transform: (T) -> R): GradewayResult<R, E> = when (this) {
    is GradewayResult.Success -> GradewayResult.Success(transform(value))
    is GradewayResult.Failure -> GradewayResult.Failure(error)
}

/**
 * Returns the successful value, or the result of [onFailure] if this result is a [GradewayResult.Failure].
 *
 * @param T the type of the successful value.
 * @param E the type of the failure error.
 * @param onFailure provides the fallback value for the failure error.
 * @return the successful value, or the value returned by [onFailure].
 */
inline fun <T, E> GradewayResult<T, E>.getOrElse(onFailure: (E) -> T): T = when (this) {
    is GradewayResult.Success -> value
    is GradewayResult.Failure -> onFailure(error)
}

/**
 * Returns the successful value, or `null` if this result is a [GradewayResult.Failure].
 *
 * @param T the type of the successful value.
 * @return the successful value, or `null`.
 */
fun <T> GradewayResult<T, *>.getOrNull(): T? = when (this) {
    is GradewayResult.Success -> value
    is GradewayResult.Failure -> null
}

/**
 * Returns the failure error, or `null` if this result is a [GradewayResult.Success].
 *
 * @param E the type of the failure error.
 * @return the failure error, or `null`.
 */
fun <E> GradewayResult<*, E>.errorOrNull(): E? = when (this) {
    is GradewayResult.Success -> null
    is GradewayResult.Failure -> error
}

/**
 * Executes [block] in a [ResultScope] and wraps its outcome in a [GradewayResult].
 *
 * If [block] completes normally, its returned value is wrapped in [GradewayResult.Success].
 * If [block] reports a typed failure through the receiver scope, that failure is returned as
 * [GradewayResult.Failure]. If [block] throws any other [Throwable], the throwable is converted to
 * a typed error by [onException] and returned as [GradewayResult.Failure].
 *
 * @param T the type of value produced when [block] completes successfully.
 * @param E the type of error produced when [block] fails.
 * @param onException converts an unexpected throwable thrown by [block] into a typed error.
 * @param block the operation to execute with access to the result scope.
 * @return a [GradewayResult.Success] containing the value returned by [block], or a
 * [GradewayResult.Failure] containing a typed error.
 */
fun <T, E> resulted(
    onException: (Throwable) -> E,
    block: ResultScope<E>.() -> T,
): GradewayResult<T, E> {
    val scope = ResultScope<E>()
    return try {
        GradewayResult.Success(scope.block())
    } catch (signal: FailureSignal) {
        scope.failureFor(signal) ?: throw signal
    } catch (throwable: Throwable) {
        GradewayResult.Failure(onException(throwable))
    }
}
