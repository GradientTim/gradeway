/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.permission

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import dev.gradienttim.gradeway.services.PermissionService
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import net.kyori.adventure.util.TriState
import java.util.*

/**
 * Provides operations for managing permissions associated with players.
 * Offers functionality to set, unset, clear, and query permissions for individual players,
 * identified either by UUID or PlayerEntity.
 */
interface PlayerPermissionService {
    /**
     * Sets a specific permission for a player, identified by their unique identifier, to either enable or disabled.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player.
     * @param permission The name of the permission to modify.
     * @param enabled Whether the permission should be enabled (true) or disabled (false). Defaults to true.
     * @return An instance of [GradewayResult], containing either a [PermissionService.SetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setPlayerPermission(
        actor: Actor,
        id: UUID,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError>

    /**
     * Enables the specified permission, the same as passing `true` for `enabled`.
     *
     * @see setPlayerPermission
     */
    fun setPlayerPermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setPlayerPermission(actor, id, permission, true)

    /**
     * Sets a specific permission for a player, identified by their associated [PlayerEntity], to either enable or disabled.
     *
     * @param actor The actor performing the operation.
     * @param entity The [PlayerEntity] representing the player for whom the permission is being modified.
     * @param permission The name of the permission to modify.
     * @param enabled A flag indicating whether the permission should be enabled (true) or disabled (false). Defaults to true.
     * @return A [GradewayResult] containing a [PermissionService.SetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setPlayerPermission(
        actor: Actor,
        entity: PlayerEntity,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError>

    /**
     * Enables the specified permission, the same as passing `true` for `enabled`.
     *
     * @see setPlayerPermission
     */
    fun setPlayerPermission(
        actor: Actor,
        entity: PlayerEntity,
        permission: String,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setPlayerPermission(actor, entity, permission, true)

    /**
     * Sets a specific permission for a player, identified by their unique identifier or name, to either enable or disabled.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player.
     * @param permission The name of the permission to modify.
     * @param enabled Whether the permission should be enabled (true) or disabled (false). Defaults to true.
     * @return An instance of [GradewayResult], containing either a [PermissionService.SetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setPlayerPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError>

    /**
     * Enables the specified permission, the same as passing `true` for `enabled`.
     *
     * @see setPlayerPermission
     */
    fun setPlayerPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setPlayerPermission(actor, idOrName, permission, true)

    /**
     * Sets multiple permissions for a player, identified by their unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player whose permissions are being modified.
     * @param permissions A map where each key is the name of a permission and the corresponding value is a boolean
     *                    indicating whether the permission should be enabled (true) or disabled (false).
     * @return A [GradewayResult] instance containing either a [PermissionService.BulkSetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setPlayerPermissions(
        actor: Actor,
        id: UUID,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError>

    /**
     * Sets multiple permissions for a player, identified by their associated [PlayerEntity].
     *
     * @param actor The actor performing the operation.
     * @param entity The [PlayerEntity] representing the player whose permissions are being modified.
     * @param permissions A map where each key is the name of a permission and the corresponding value is a boolean
     *                    indicating whether the permission should be enabled (true) or disabled (false).
     * @return An instance of [GradewayResult], containing either a [PermissionService.BulkSetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setPlayerPermissions(
        actor: Actor,
        entity: PlayerEntity,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError>

    /**
     * Sets multiple permissions for a player, identified by their unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player whose permissions are being modified.
     * @param permissions A map where each key is the name of a permission and the corresponding value is a boolean
     *                    indicating whether the permission should be enabled (true) or disabled (false).
     * @return A [GradewayResult] instance containing either a [PermissionService.BulkSetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setPlayerPermissions(
        actor: Actor,
        idOrName: String,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError>

    /**
     * Revokes a specific permission for a player, identified by their unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player from whom the permission will be revoked.
     * @param permission The name of the permission to be revoked.
     * @return A [GradewayResult] containing a [PermissionService.UnsetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetPlayerPermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError>

    /**
     * Revokes a specific permission for a player, identified by their associated [PlayerEntity].
     *
     * @param actor The actor performing the operation.
     * @param entity The [PlayerEntity] representing the player whose permission is being revoked.
     * @param permission The name of the permission to be revoked.
     * @return A [GradewayResult] containing a [PermissionService.UnsetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetPlayerPermission(
        actor: Actor,
        entity: PlayerEntity,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError>

    /**
     * Revokes a specific permission for a player, identified by their unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player from whom the permission will be revoked.
     * @param permission The name of the permission to be revoked.
     * @return A [GradewayResult] containing a [PermissionService.UnsetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetPlayerPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError>

    /**
     * Revokes multiple permissions for a player, identified by their unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player whose permissions will be revoked.
     * @param permissions A collection of permission names to be revoked for the specified player.
     * @return A [GradewayResult] containing a [PermissionService.BulkUnsetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetPlayerPermissions(
        actor: Actor,
        id: UUID,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError>

    /**
     * Revokes multiple permissions for a player, identified by their associated [PlayerEntity].
     *
     * @param actor The actor performing the operation.
     * @param entity The [PlayerEntity] representing the player whose permissions will be revoked.
     * @param permissions A collection of permission names to be revoked for the specified player.
     * @return A [GradewayResult] containing a [PermissionService.BulkUnsetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetPlayerPermissions(
        actor: Actor,
        entity: PlayerEntity,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError>

    /**
     * Revokes multiple permissions for a player, identified by their unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player whose permissions will be revoked.
     * @param permissions A collection of permission names to be revoked for the specified player.
     * @return A [GradewayResult] containing a [PermissionService.BulkUnsetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetPlayerPermissions(
        actor: Actor,
        idOrName: String,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError>

    /**
     * Clears all permissions associated with a specific player, identified by their unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player whose permissions should be removed.
     * @return A [GradewayResult] containing a [PermissionService.ClearPermissionsError] if an error occurs,
     *         or `Unit` if the update succeeds.
     */
    fun clearPlayerPermissions(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError>

    /**
     * Removes all permissions associated with the specified player.
     *
     * @param actor The actor performing the operation.
     * @param entity The [PlayerEntity] representing the player whose permissions should be cleared.
     * @return A [GradewayResult] containing a [PermissionService.ClearPermissionsError] if an error occurs,
     *         or `Unit` if the update succeeds.
     */
    fun clearPlayerPermissions(
        actor: Actor,
        entity: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError>

    /**
     * Clears all permissions associated with a specific player, identified by their unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player whose permissions should be removed.
     * @return A [GradewayResult] containing a [PermissionService.ClearPermissionsError] if an error occurs,
     *         or `Unit` if the update succeeds.
     */
    fun clearPlayerPermissions(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError>

    /**
     * Checks if a player, identified by their unique identifier, has a specific permission.
     *
     * @param id The unique identifier of the player.
     * @param permission The name of the permission to check.
     * @return [TriState.TRUE] if the permission is enabled, [TriState.NOT_SET] if it is not configured or the player
     *         is not found, [TriState.FALSE] if the permission is explicitly disabled.
     */
    fun hasPlayerPermission(id: UUID, permission: String): Boolean

    /**
     * Checks if a player, represented by their [PlayerEntity], has a specific permission.
     *
     * @param entity The [PlayerEntity] representing the player whose permission is being checked.
     * @param permission The name of the permission to verify.
     * @return [TriState.TRUE] if the permission is enabled, [TriState.NOT_SET] if it is not configured or disabled,
     *         [TriState.FALSE] if the player entity is not found.
     */
    fun hasPlayerPermission(entity: PlayerEntity, permission: String): Boolean

    /**
     * Checks if a player, identified by their unique identifier or name, has a specific permission.
     *
     * @param idOrName The unique identifier or name of the player.
     * @param permission The name of the permission to check.
     * @return [TriState.TRUE] if the permission is enabled, [TriState.NOT_SET] if it is not configured or the player
     *         is not found, [TriState.FALSE] if the permission is explicitly disabled.
     */
    fun hasPlayerPermission(idOrName: String, permission: String): Boolean

    /**
     * Checks if a player, identified by their UUID, has at least one of the specified permissions.
     *
     * @param id The unique identifier (UUID) of the player whose permissions are being checked.
     * @param permissions A collection of permission strings to check against the player's permissions.
     * @return [TriState.TRUE] if at least one permission is enabled, [TriState.FALSE] if permissions are found but
     *         none enabled, [TriState.NOT_SET] if none of the permissions are configured or the player is not found.
     */
    fun hasPlayerAnyPermissions(id: UUID, permissions: Collection<String>): Boolean

    /**
     * Checks if the given player entity has any of the specified permissions.
     *
     * @param entity The player entity to check for permissions.
     * @param permissions A collection of permission strings to verify against the player entity.
     * @return [TriState.TRUE] if at least one permission is enabled, [TriState.FALSE] if permissions are found but
     *         none enabled, [TriState.NOT_SET] if none of the permissions are configured.
     */
    fun hasPlayerAnyPermissions(entity: PlayerEntity, permissions: Collection<String>): Boolean

    /**
     * Checks if a player, identified by their unique identifier or name, has at least one of the specified permissions.
     *
     * @param idOrName The unique identifier or name of the player whose permissions are being checked.
     * @param permissions A collection of permission strings to check against the player's permissions.
     * @return [TriState.TRUE] if at least one permission is enabled, [TriState.FALSE] if permissions are found but
     *         none enabled, [TriState.NOT_SET] if none of the permissions are configured or the player is not found.
     */
    fun hasPlayerAnyPermissions(idOrName: String, permissions: Collection<String>): Boolean

    /**
     * Checks if a player identified by their UUID has all the specified permissions.
     *
     * @param id The unique identifier (UUID) of the player whose permissions are being checked.
     * @param permissions The collection of permissions to verify against the player's assigned permissions.
     * @return [TriState.TRUE] if all permissions are enabled, [TriState.FALSE] if a permission is found but disabled,
     *         [TriState.NOT_SET] if any permission is not configured or the player is not found.
     */
    fun hasPlayerAllPermissions(id: UUID, permissions: Collection<String>): Boolean

    /**
     * Checks if a player entity has all the specified permissions.
     *
     * @param entity The player entity to check.
     * @param permissions The collection of permissions to validate against the player's permissions.
     * @return [TriState.TRUE] if all permissions are enabled, [TriState.FALSE] if a permission is found but disabled,
     *         [TriState.NOT_SET] if any permission is not configured.
     */
    fun hasPlayerAllPermissions(entity: PlayerEntity, permissions: Collection<String>): Boolean

    /**
     * Checks if a player, identified by their unique identifier or name, has all the specified permissions.
     *
     * @param idOrName The unique identifier or name of the player whose permissions are being checked.
     * @param permissions The collection of permissions to verify against the player's assigned permissions.
     * @return [TriState.TRUE] if all permissions are enabled, [TriState.FALSE] if a permission is found but disabled,
     *         [TriState.NOT_SET] if any permission is not configured or the player is not found.
     */
    fun hasPlayerAllPermissions(idOrName: String, permissions: Collection<String>): Boolean

    /**
     * Retrieves the permissions assigned to a player identified by their unique identifier.
     *
     * @param id The unique identifier of the player whose permissions are being fetched.
     * @return A map where the keys represent permission names and the values are booleans
     * indicating whether the permission is granted (true) or denied (false).
     */
    fun getPlayerPermissions(id: UUID): Set<PlayerPermissionEntity>

    /**
     * Retrieves the permission mapping for a given player.
     *
     * @param entity the player entity for which the permissions are being fetched.
     * @return a map where the keys represent permission names and the values indicate
     * whether the player has the corresponding permission (true) or not (false).
     */
    fun getPlayerPermissions(entity: PlayerEntity): Set<PlayerPermissionEntity>

    /**
     * Retrieves the permissions assigned to a player identified by their unique identifier or name.
     *
     * @param idOrName The unique identifier or name of the player whose permissions are being fetched.
     * @return A map where the keys represent permission names and the values are booleans
     * indicating whether the permission is granted (true) or denied (false).
     */
    fun getPlayerPermissions(idOrName: String): Set<PlayerPermissionEntity>

    /**
     * Resolves the full set of permissions effectively granted to a player, i.e., their own enabled
     * permissions plus permissions inherited from assigned templates and every active (non-expired,
     * non-paused) role assigned to them (including each role's groups and parent roles, recursively).
     *
     * @param id The unique identifier of the player.
     * @return The set of [PermissionEntity] instances effectively granted to the player.
     */
    fun getEffectivePlayerPermissions(id: UUID): Set<PermissionEntity>

    /**
     * Resolves the full set of permissions effectively granted to a player, i.e., their own enabled
     * permissions plus permissions inherited from assigned templates and every active (non-expired,
     * non-paused) role assigned to them (including each role's groups and parent roles, recursively).
     *
     * @param entity The player entity.
     * @return The set of [PermissionEntity] instances effectively granted to the player.
     */
    fun getEffectivePlayerPermissions(entity: PlayerEntity): Set<PermissionEntity>

    /**
     * Resolves the full set of permissions effectively granted to a player, i.e., their own enabled
     * permissions plus permissions inherited from assigned templates and every active (non-expired,
     * non-paused) role assigned to them (including each role's groups and parent roles, recursively).
     *
     * @param idOrName The unique identifier or name of the player.
     * @return The set of [PermissionEntity] instances effectively granted to the player.
     */
    fun getEffectivePlayerPermissions(idOrName: String): Set<PermissionEntity>

    /**
     * Checks whether a player effectively has the specified permission, considering their own
     * permissions plus everything inherited from templates and their active roles (including each
     * role's groups and parent roles).
     *
     * @param id The unique identifier of the player.
     * @param permission The name of the permission to check.
     * @return `true` if the player effectively has the permission, otherwise `false`.
     */
    fun hasEffectivePlayerPermission(id: UUID, permission: String): Boolean

    /**
     * Checks whether a player effectively has the specified permission, considering their own
     * permissions plus everything inherited from templates and their active roles (including each
     * role's groups and parent roles).
     *
     * @param entity The player entity to check.
     * @param permission The name of the permission to check.
     * @return `true` if the player effectively has the permission, otherwise `false`.
     */
    fun hasEffectivePlayerPermission(entity: PlayerEntity, permission: String): Boolean

    /**
     * Checks whether a player effectively has the specified permission, considering their own
     * permissions plus everything inherited from templates and their active roles (including each
     * role's groups and parent roles).
     *
     * @param idOrName The unique identifier or name of the player.
     * @param permission The name of the permission to check.
     * @return `true` if the player effectively has the permission, otherwise `false`.
     */
    fun hasEffectivePlayerPermission(idOrName: String, permission: String): Boolean
}
