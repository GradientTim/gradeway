/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.bukkit.platform.stores

import dev.gradienttim.gradeway.utilities.Store
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.resulted
import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.persistence.PersistentDataType
import java.util.*

class BukkitPersistentNotificationStore : Store<UUID, Boolean> {
    override fun set(key: UUID, value: Boolean): GradewayResult<Boolean, Store.SetError> =
        resulted<_, Store.SetError>(Store.SetError::Unexpected) {
            val player = Bukkit.getPlayer(key) ?: return@resulted false
            player.persistentDataContainer.set(KEY, PersistentDataType.BOOLEAN, value)
            true
        }

    override fun unset(key: UUID): GradewayResult<Boolean, Store.UnsetError> =
        resulted<_, Store.UnsetError>(Store.UnsetError::Unexpected) {
            val player = Bukkit.getPlayer(key) ?: return@resulted false
            player.persistentDataContainer.remove(KEY)
            true
        }

    override fun get(key: UUID): Boolean? {
        val player = Bukkit.getPlayer(key) ?: return false
        return runCatching {
            player.persistentDataContainer.get(KEY, PersistentDataType.BOOLEAN)
        }.getOrNull()
    }

    override fun clear(): GradewayResult<Unit, Store.ClearError> =
        resulted<_, Store.ClearError>(Store.ClearError::Unexpected) {
            fail(Store.ClearError.Unexpected(Throwable("Unable to clear data on persistent bukkit store.")))
        }

    companion object {
        private val KEY = NamespacedKey.fromString("gradeway:notification_store")!!
    }
}
