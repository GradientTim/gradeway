/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.platform.stores

import dev.gradienttim.gradeway.utilities.Store
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.resulted
import java.util.*

class MemoryUuidBooleanStore : Store<UUID, Boolean> {
    private val store = mutableMapOf<UUID, Boolean>()

    override fun set(
        key: UUID,
        value: Boolean,
    ): GradewayResult<Boolean, Store.SetError> = resulted<_, Store.SetError>(Store.SetError::Unexpected) {
        store[key] = value
        true
    }

    override fun unset(
        key: UUID,
    ): GradewayResult<Boolean, Store.UnsetError> = resulted<_, Store.UnsetError>(Store.UnsetError::Unexpected) {
        store.remove(key) != null
    }

    override fun get(
        key: UUID,
    ): Boolean? = store[key]

    override fun clear(): GradewayResult<Unit, Store.ClearError> =
        resulted<_, Store.ClearError>(Store.ClearError::Unexpected) {
            store.clear()
        }
}
