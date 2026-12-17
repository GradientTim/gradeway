/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.shared

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.services.PermissionService
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import java.util.*

/**
 * A service interface for managing and querying permissions for entities.
 *
 * @param TEntity The type of entity for which permissions are managed.
 */
interface SharedPermissionService<TEntity, TPermissionEntity> {
    /**
     * Sets the specified permission for the entity identified by the given ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the entity for which the permission is being set.
     * @param permission The name of the permission to set.
     * @param enabled A flag indicating whether the permission should be enabled or disabled.
     * @return An instance of [GradewayResult] containing either a [PermissionService.SetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setPermission(
        actor: Actor,
        id: UUID,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError>

    /**
     * Enables the specified permission, the same as passing `true` for `enabled`.
     *
     * @see setPermission
     */
    fun setPermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setPermission(actor, id, permission, true)

    /**
     * Sets the specified permission for the given entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The entity for which the permission is being set.
     * @param permission The name of the permission to set.
     * @param enabled A flag indicating whether the permission should be enabled or disabled.
     * @return An instance of [GradewayResult] containing either a [PermissionService.SetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setPermission(
        actor: Actor,
        entity: TEntity,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError>

    /**
     * Enables the specified permission, the same as passing `true` for `enabled`.
     *
     * @see setPermission
     */
    fun setPermission(
        actor: Actor,
        entity: TEntity,
        permission: String,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setPermission(actor, entity, permission, true)

    /**
     * Sets the specified permission for the entity identified by the given unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the entity for which the permission is being set.
     * @param permission The name of the permission to set.
     * @param enabled A flag indicating whether the permission should be enabled or disabled.
     * @return An instance of [GradewayResult] containing either a [PermissionService.SetPermissionError] if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError>

    /**
     * Enables the specified permission, the same as passing `true` for `enabled`.
     *
     * @see setPermission
     */
    fun setPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setPermission(actor, idOrName, permission, true)

    /**
     * Sets multiple permissions for the entity identified by the given ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the entity for which permissions are being set.
     * @param permissions A map of permission names to their enabled states, where the map key represents the
     *                    permission name and the value represents whether the permission should be enabled (true)
     *                    or disabled (false).
     * @return A [GradewayResult] containing either a [PermissionService.BulkSetPermissionError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun setPermissions(
        actor: Actor,
        id: UUID,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError>

    /**
     * Sets multiple permissions for the specified entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The entity for which permissions are being set.
     * @param permissions A map of permission names to their enabled states, where the map key represents the
     *                    permission name and the value represents whether the permission should be enabled (true)
     *                    or disabled (false).
     * @return A [GradewayResult] containing either a [PermissionService.BulkSetPermissionError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun setPermissions(
        actor: Actor,
        entity: TEntity,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError>

    /**
     * Sets multiple permissions for the entity identified by the given unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the entity for which permissions are being set.
     * @param permissions A map of permission names to their enabled states, where the map key represents the
     *                    permission name and the value represents whether the permission should be enabled (true)
     *                    or disabled (false).
     * @return A [GradewayResult] containing either a [PermissionService.BulkSetPermissionError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun setPermissions(
        actor: Actor,
        idOrName: String,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError>

    /**
     * Removes the specified permission for the entity identified by the given ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the entity whose permission is to be removed.
     * @param permission The name of the permission to unset.
     * @return A [GradewayResult] containing either a [PermissionService.UnsetPermissionError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun unsetPermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError>

    /**
     * Removes the specified permission for the given entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The entity for which the permission is to be removed.
     * @param permission The name of the permission to unset.
     * @return A [GradewayResult] containing either a [PermissionService.UnsetPermissionError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun unsetPermission(
        actor: Actor,
        entity: TEntity,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError>

    /**
     * Removes the specified permission for the entity identified by the given unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the entity whose permission is to be removed.
     * @param permission The name of the permission to unset.
     * @return A [GradewayResult] containing either a [PermissionService.UnsetPermissionError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun unsetPermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError>

    /**
     * Removes multiple permissions for the entity identified by the given ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the entity whose permissions are to be removed.
     * @param permissions A list of permission names to unset.
     * @return A [GradewayResult] containing either a [PermissionService.BulkUnsetPermissionError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun unsetPermissions(
        actor: Actor,
        id: UUID,
        permissions: List<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError>

    /**
     * Removes multiple permissions for the specified entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The entity for which permissions are to be removed.
     * @param permissions A list of permission names to unset from the specified entity.
     * @return A [GradewayResult] containing either a [PermissionService.BulkUnsetPermissionError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun unsetPermissions(
        actor: Actor,
        entity: TEntity,
        permissions: List<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError>

    /**
     * Removes multiple permissions for the entity identified by the given unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the entity whose permissions are to be removed.
     * @param permissions A list of permission names to unset from the specified entity.
     * @return A [GradewayResult] containing either a [PermissionService.BulkUnsetPermissionError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun unsetPermissions(
        actor: Actor,
        idOrName: String,
        permissions: List<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError>

    /**
     * Clears all permissions associated with the entity identified by the given unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the entity whose permissions are to be cleared.
     * @return A [GradewayResult] containing either a [PermissionService.ClearPermissionsError] if an error occurs
     *         or `true` if the update succeeds.
     */
    fun clearPermissions(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError>

    /**
     * Clears all permissions associated with the specified entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The entity whose permissions are to be cleared.
     * @return A [GradewayResult] containing either a [PermissionService.ClearPermissionsError] if an error occurs during
     *         or `true` if the update succeeds.
     */
    fun clearPermissions(
        actor: Actor,
        entity: TEntity,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError>

    /**
     * Clears all permissions associated with the entity identified by the given unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the entity whose permissions are to be cleared.
     * @return A [GradewayResult] containing either a [PermissionService.ClearPermissionsError] if an error occurs during
     *         or `true` if the update succeeds.
     */
    fun clearPermissions(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError>

    /**
     * Checks whether the entity identified by the given ID has the specified permission.
     *
     * @param id The unique identifier of the entity whose permission is being checked.
     * @param permission The name of the permission to verify for the specified entity.
     * @return True if the entity has the specified permission; false otherwise.
     */
    fun hasPermission(
        id: UUID,
        permission: String,
    ): Boolean

    /**
     * Checks if the specified entity has the given permission.
     *
     * @param entity The entity for which the permission is being checked.
     * @param permission The name of the permission to verify for the specified entity.
     * @return True if the entity has the specified permission; false otherwise.
     */
    fun hasPermission(
        entity: TEntity,
        permission: String,
    ): Boolean

    /**
     * Checks whether the entity identified by the given unique identifier or name has the specified permission.
     *
     * @param idOrName The unique identifier or name of the entity whose permission is being checked.
     * @param permission The name of the permission to verify for the specified entity.
     * @return True if the entity has the specified permission; false otherwise.
     */
    fun hasPermission(
        idOrName: String,
        permission: String,
    ): Boolean

    /**
     * Checks whether the entity identified by the given ID has at least one of the specified permissions.
     *
     * @param id The unique identifier of the entity whose permissions are being checked.
     * @param permissions A list of permission names to check for the specified entity.
     * @return True if the entity has at least one of the specified permissions; false otherwise.
     */
    fun hasAnyPermissions(
        id: UUID,
        permissions: List<String>,
    ): Boolean

    /**
     * Checks if the given entity has any of the specified permissions.
     *
     * @param entity The entity to check for permissions.
     * @param permissions A list of permissions to verify against the entity.
     * @return True if the entity has at least one of the specified permissions, false otherwise.
     */
    fun hasAnyPermissions(
        entity: TEntity,
        permissions: List<String>,
    ): Boolean

    /**
     * Checks if the entity identified by the given unique identifier or name has at least one of the
     * specified permissions.
     *
     * @param idOrName The unique identifier or name of the entity whose permissions are being checked.
     * @param permissions A list of permission names to check for the specified entity.
     * @return True if the entity has at least one of the specified permissions; false otherwise.
     */
    fun hasAnyPermissions(
        idOrName: String,
        permissions: List<String>,
    ): Boolean

    /**
     * Checks if the given entity identified by its UUID has all the specified permissions.
     *
     * @param id The unique identifier of the entity whose permissions are being checked.
     * @param permissions A list of permissions to verify for the given entity.
     * @return `true` if the entity possesses all the specified permissions, otherwise `false`.
     */
    fun hasAllPermissions(
        id: UUID,
        permissions: List<String>,
    ): Boolean

    /**
     * Checks if the specified entity has all the permissions provided in the list.
     *
     * @param entity The entity for which the permissions are being checked.
     * @param permissions A list of permissions to verify against the entity.
     * @return `true` if the entity possesses all the specified permissions, otherwise `false`.
     */
    fun hasAllPermissions(
        entity: TEntity,
        permissions: List<String>,
    ): Boolean

    /**
     * Checks if the entity identified by the given unique identifier or name has all the permissions
     * provided in the list.
     *
     * @param idOrName The unique identifier or name of the entity for which the permissions are being checked.
     * @param permissions A list of permissions to verify against the entity.
     * @return `true` if the entity possesses all the specified permissions, otherwise `false`.
     */
    fun hasAllPermissions(
        idOrName: String,
        permissions: List<String>,
    ): Boolean

    /**
     * Retrieves the permissions associated with a specific ID.
     *
     * @param id The unique identifier for which permissions are being retrieved.
     * @return A map where the keys represent permission names and the values indicate
     * whether the permission is granted (true) or denied (false).
     */
    fun getPermissions(
        id: UUID,
    ): Set<TPermissionEntity>

    /**
     * Retrieves a map of permissions for the given entity, where the keys represent permission names
     * and the values indicate whether each permission is granted or not.
     *
     * @param entity The entity for which permissions are being retrieved.
     * @return A map where the keys are permission names and the values are booleans indicating whether
     *         each permission is granted (true) or denied (false).
     */
    fun getPermissions(
        entity: TEntity,
    ): Set<TPermissionEntity>

    /**
     * Retrieves a map of permissions for the entity identified by the given unique identifier or name,
     * where the keys represent permission names and the values indicate whether each permission is
     * granted or not.
     *
     * @param idOrName The unique identifier or name of the entity for which permissions are being retrieved.
     * @return A map where the keys are permission names and the values are booleans indicating whether
     *         each permission is granted (true) or denied (false).
     */
    fun getPermissions(
        idOrName: String,
    ): Set<TPermissionEntity>
}
