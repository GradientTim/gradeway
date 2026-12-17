/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.managers

import dev.gradienttim.gradeway.utilities.lifecycle.error.LifecycleResult
import dev.gradienttim.gradeway.utilities.lifecycle.error.lifecycle
import java.util.concurrent.ConcurrentHashMap

class CommonKnownPermissionManager : KnownPermissionsManager {
    override val registry: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override fun unload(): LifecycleResult = lifecycle {
        registry.clear()
    }

    override fun seed(permissions: Collection<String>) {
        permissions.forEach(::record)
    }

    override fun record(permission: String) {
        registry.add(permission)
    }
}
