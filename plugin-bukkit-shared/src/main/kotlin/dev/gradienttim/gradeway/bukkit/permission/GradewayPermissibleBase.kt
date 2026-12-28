/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.bukkit.permission

import dev.gradienttim.gradeway.GradewayLifecycle
import dev.gradienttim.gradeway.bukkit.config.BukkitPlatformConfig
import dev.gradienttim.gradeway.permission.PermissionState
import org.bukkit.entity.Player
import org.bukkit.permissions.PermissibleBase
import org.bukkit.permissions.Permission

class GradewayPermissibleBase(
  private val gradeway: GradewayLifecycle<BukkitPlatformConfig>?,
  val player: Player?,
) : PermissibleBase(player) {
  override fun isPermissionSet(name: String): Boolean {
    gradeway?.knownPermissions?.record(name)

    val playerId = player?.uniqueId ?: return false
    val gradeway = gradeway ?: return super.isPermissionSet(name)
    return gradeway.playerPermissions.getEffectivePermissionState(playerId, name) !=
      PermissionState.NOT_SET
  }

  override fun isPermissionSet(perm: Permission): Boolean = this.isPermissionSet(perm.name)

  override fun hasPermission(perm: Permission): Boolean = this.hasPermission(perm.name)

  override fun hasPermission(inName: String): Boolean {
    gradeway?.knownPermissions?.record(inName)

    val playerId = player?.uniqueId ?: return false
    val gradeway = gradeway ?: return super.hasPermission(inName)
    return gradeway.playerPermissions.hasEffectivePermission(playerId, inName)
  }

  override fun isOp(): Boolean {
    if (gradeway?.configs?.platformEntry?.config?.disableOp == true) {
      if (player?.isOp == true) {
        isOp = false
      }
      return false
    }
    return false
  }
}
