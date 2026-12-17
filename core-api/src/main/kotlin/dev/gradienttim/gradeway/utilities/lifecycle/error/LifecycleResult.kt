/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.utilities.lifecycle.error

import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.ResultScope
import dev.gradienttim.gradeway.utilities.result.resulted

typealias LifecycleResult = GradewayResult<Unit, LifecycleError>
typealias LifecycleResultScope = ResultScope<LifecycleError>

fun lifecycle(block: LifecycleResultScope.() -> Unit): LifecycleResult =
    resulted(LifecycleError::Unexpected, block)
