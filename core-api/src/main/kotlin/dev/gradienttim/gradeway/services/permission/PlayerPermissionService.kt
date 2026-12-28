/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.permission

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import dev.gradienttim.gradeway.services.shared.SharedPermissionService
import dev.gradienttim.gradeway.services.shared.SharedPermissionService.SetPermissionError
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import java.time.Instant
import java.util.*

/**
 * Manages the permissions of players.
 *
 * The effective permissions of a player are their own permissions plus those of their templates and
 * every active (not paused, not expired) role, including the groups and parents of each role. The
 * player wins over their roles, roles with a higher effective weight win over lower ones, and all
 * roles win over their parents.
 *
 * Permissions of a player can be temporary. They have no effect anymore as soon as they expire, and
 * are removed shortly after.
 */
interface PlayerPermissionService : SharedPermissionService<PlayerEntity, PlayerPermissionEntity> {
  /**
   * Sets a permission that can expire. If the player already has the permission, its state and
   * expiry are replaced. The overloads without `untilAt` make it permanent.
   *
   * @param actor The actor performing the operation.
   * @param id The unique identifier of the player.
   * @param permission The permission to set.
   * @param enabled Whether the permission is allowed (`true`) or denied (`false`).
   * @param untilAt When the permission expires, or null if it is permanent.
   * @return A [GradewayResult] containing a [SetPermissionError] if the operation fails, which is
   *   [SetPermissionError.UntilInPast] if [untilAt] is not in the future.
   */
  fun setPermission(
    actor: Actor,
    id: UUID,
    permission: String,
    enabled: Boolean,
    untilAt: Instant?,
  ): GradewayResult<Unit, SetPermissionError>

  /**
   * Sets a permission that can expire.
   *
   * @param entity The player.
   * @see setPermission
   */
  fun setPermission(
    actor: Actor,
    entity: PlayerEntity,
    permission: String,
    enabled: Boolean,
    untilAt: Instant?,
  ): GradewayResult<Unit, SetPermissionError>

  /**
   * Sets a permission that can expire.
   *
   * @param idOrName The unique identifier or name of the player.
   * @see setPermission
   */
  fun setPermission(
    actor: Actor,
    idOrName: String,
    permission: String,
    enabled: Boolean,
    untilAt: Instant?,
  ): GradewayResult<Unit, SetPermissionError>

  /**
   * Removes the expired permissions of a player.
   *
   * @param actor The actor performing the operation.
   * @param player The player whose expired permissions should be removed.
   * @return The removed permissions, or a [RemoveExpiredPermissionsError] if the operation fails.
   */
  fun removeExpiredPermissions(
    actor: Actor,
    player: PlayerEntity,
  ): GradewayResult<List<String>, RemoveExpiredPermissionsError>

  /**
   * Removes the expired permissions of every player. Gradeway already does this regularly.
   *
   * @param actor The actor performing the operation.
   * @return The removed permissions by the identifier of their player, or a
   *   [RemoveExpiredPermissionsError] if the operation fails.
   */
  fun removeExpiredPermissions(
    actor: Actor,
  ): GradewayResult<Map<UUID, List<String>>, RemoveExpiredPermissionsError>

  sealed interface RemoveExpiredPermissionsError {
    data class Unexpected(val throwable: Throwable) : RemoveExpiredPermissionsError
  }
}
