/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.permission

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RolePermissionEntity
import dev.gradienttim.gradeway.services.PermissionService
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import java.util.*

/**
 * Provides services for managing permissions associated with roles.
 * Allows setting, unsetting, clearing, and querying permissions for roles by their identifiers
 * or corresponding entities.
 */
interface RolePermissionService {
    /**
     * Sets a specific permission for a role identified by its UUID.
     * The permission can be enabled or disabled based on the `enabled` parameter.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the role.
     * @param permission The name of the permission to be set.
     * @param enabled A flag indicating whether the permission should be enabled or disabled.
     * @return Either a `PermissionService.SetPermissionError` if an error occurs
     *         or `true` if the update succeeds.
     */
    fun setRolePermission(
        actor: Actor,
        id: UUID,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError>

    /**
     * Enables the specified permission, the same as passing `true` for `enabled`.
     *
     * @see setRolePermission
     */
    fun setRolePermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setRolePermission(actor, id, permission, true)

    /**
     * Sets a specific permission for a role entity. The permission can be enabled or disabled
     * depending on the value of the `enabled` parameter.
     *
     * @param actor The actor performing the operation.
     * @param entity The role entity for which the permission is to be set.
     * @param permission The name of the permission to be set.
     * @param enabled A flag indicating whether the permission should be enabled or disabled.
     * @return Either an instance of `PermissionService.SetPermissionError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun setRolePermission(
        actor: Actor,
        entity: RoleEntity,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError>

    /**
     * Enables the specified permission, the same as passing `true` for `enabled`.
     *
     * @see setRolePermission
     */
    fun setRolePermission(
        actor: Actor,
        entity: RoleEntity,
        permission: String,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setRolePermission(actor, entity, permission, true)

    /**
     * Sets a specific permission for a role identified by its unique identifier or name.
     * The permission can be enabled or disabled based on the `enabled` parameter.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the role.
     * @param permission The name of the permission to be set.
     * @param enabled A flag indicating whether the permission should be enabled or disabled.
     * @return Either a `PermissionService.SetPermissionError` if an error occurs
     *         or `true` if the update succeeds.
     */
    fun setRolePermission(
        actor: Actor,
        idOrName: String,
        permission: String,
        enabled: Boolean,
    ): GradewayResult<Unit, PermissionService.SetPermissionError>

    /**
     * Enables the specified permission, the same as passing `true` for `enabled`.
     *
     * @see setRolePermission
     */
    fun setRolePermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ): GradewayResult<Unit, PermissionService.SetPermissionError> =
        setRolePermission(actor, idOrName, permission, true)

    /**
     * Assigns multiple permissions to a role identified by its UUID.
     * Each permission in the map can be enabled or disabled based on its associated value.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the role.
     * @param permissions A map where the key is the name of the permission and the value is a boolean
     * indicating whether the permission should be enabled (true) or disabled (false).
     * @return Either an instance of `PermissionService.BulkSetPermissionError` if an error occurs during the operation,
     *         or `true` if the update succeeds.
     */
    fun setRolePermissions(
        actor: Actor,
        id: UUID,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError>

    /**
     * Assigns multiple permissions to a given role entity.
     * Each permission in the map can either be enabled or disabled based on its associated value.
     *
     * @param actor The actor performing the operation.
     * @param entity The role entity to which the permissions will be assigned.
     * @param permissions A map where each key represents a permission name, and each value is a boolean
     *                    indicating whether the permission should be enabled (true) or disabled (false).
     * @return Either an instance of `PermissionService.BulkSetPermissionError` if an error occurs during the operation,
     *         or `true` if the update succeeds.
     */
    fun setRolePermissions(
        actor: Actor,
        entity: RoleEntity,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError>

    /**
     * Assigns multiple permissions to a role identified by its unique identifier or name.
     * Each permission in the map can be enabled or disabled based on its associated value.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the role.
     * @param permissions A map where the key is the name of the permission and the value is a boolean
     * indicating whether the permission should be enabled (true) or disabled (false).
     * @return Either an instance of `PermissionService.BulkSetPermissionError` if an error occurs during the operation,
     *         or `true` if the update succeeds.
     */
    fun setRolePermissions(
        actor: Actor,
        idOrName: String,
        permissions: Map<String, Boolean>,
    ): GradewayResult<Unit, PermissionService.BulkSetPermissionError>

    /**
     * Removes a specific permission from a role identified by its UUID.
     * If the operation fails, an error indicating the cause will be returned.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the role from which the permission should be removed.
     * @param permission The name of the permission to be unset.
     * @return Either an instance of `PermissionService.UnsetPermissionError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetRolePermission(
        actor: Actor,
        id: UUID,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError>

    /**
     * Removes a specific permission from the given role entity.
     * If the operation fails, an error indicating the cause will be returned.
     *
     * @param actor The actor performing the operation.
     * @param entity The role entity from which the permission should be removed.
     * @param permission The name of the permission to be unset.
     * @return Either an instance of `PermissionService.UnsetPermissionError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetRolePermission(
        actor: Actor,
        entity: RoleEntity,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError>

    /**
     * Removes a specific permission from a role identified by its unique identifier or name.
     * If the operation fails, an error indicating the cause will be returned.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the role from which the permission should be removed.
     * @param permission The name of the permission to be unset.
     * @return Either an instance of `PermissionService.UnsetPermissionError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetRolePermission(
        actor: Actor,
        idOrName: String,
        permission: String,
    ): GradewayResult<Unit, PermissionService.UnsetPermissionError>

    /**
     * Removes multiple permissions from a role identified by its UUID.
     * If the operation fails, an error indicating the cause will be returned.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the role from which the permissions should be removed.
     * @param permissions A collection of permission names to be unset.
     * @return Either an instance of `PermissionService.BulkUnsetPermissionError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetRolePermissions(
        actor: Actor,
        id: UUID,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError>

    /**
     * Removes multiple permissions from the given role entity.
     * If the operation fails, an error indicating the cause will be returned.
     *
     * @param actor The actor performing the operation.
     * @param entity The role entity from which the permissions should be removed.
     * @param permissions A collection of permission names to be unset.
     * @return Either an instance of `PermissionService.BulkUnsetPermissionError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetRolePermissions(
        actor: Actor,
        entity: RoleEntity,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError>

    /**
     * Removes multiple permissions from a role identified by its unique identifier or name.
     * If the operation fails, an error indicating the cause will be returned.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the role from which the permissions should be removed.
     * @param permissions A collection of permission names to be unset.
     * @return Either an instance of `PermissionService.BulkUnsetPermissionError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun unsetRolePermissions(
        actor: Actor,
        idOrName: String,
        permissions: Collection<String>,
    ): GradewayResult<Unit, PermissionService.BulkUnsetPermissionError>

    /**
     * Clears all permissions associated with a role identified by its unique UUID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the role whose permissions need to be cleared.
     * @return Either an instance of `PermissionService.ClearPermissionsError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun clearRolePermissions(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError>

    /**
     * Clears all permissions associated with the provided role entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The role entity whose permissions need to be cleared.
     * @return Either an instance of `PermissionService.ClearPermissionsError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun clearRolePermissions(
        actor: Actor,
        entity: RoleEntity,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError>

    /**
     * Clears all permissions associated with a role identified by its unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the role whose permissions need to be cleared.
     * @return Either an instance of `PermissionService.ClearPermissionsError` if an error occurs,
     *         or `true` if the update succeeds.
     */
    fun clearRolePermissions(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsError>

    /**
     * Checks whether an entity with the given ID has the specified role permission.
     *
     * @param id The unique identifier of the entity whose permissions are being checked.
     * @param permission The name of the permission to be verified.
     * @return A TriState value indicating whether the permission is granted (true), denied (false),
     *         or if the state is indeterminate (unknown).
     */
    fun hasRolePermission(id: UUID, permission: String): Boolean

    /**
     * Checks whether an entity with the given ID has the specified role permission.
     *
     * @param entity The role entity to check for permissions.
     * @param permission The name of the permission to be verified.
     * @return A TriState value indicating whether the permission is granted (true), denied (false),
     *         or if the state is indeterminate (unknown).
     */
    fun hasRolePermission(entity: RoleEntity, permission: String): Boolean

    /**
     * Checks whether an entity with the given ID or Name has the specified role permission.
     *
     * @param idOrName The unique identifier or name of the role.
     * @param permission The name of the permission to be verified.
     * @return A TriState value indicating whether the permission is granted (true), denied (false),
     *         or if the state is indeterminate (unknown).
     */
    fun hasRolePermission(idOrName: String, permission: String): Boolean

    /**
     * Checks if a role identified by its unique UUID has at least one of the specified permissions.
     *
     * @param id The unique identifier of the role.
     * @param permissions A collection of permission names to check.
     * @return `true` if the role has any of the specified permissions, otherwise `false`.
     */
    fun hasRoleAnyPermissions(id: UUID, permissions: Collection<String>): Boolean

    /**
     * Checks if the given role entity has any of the specified permissions.
     *
     * @param entity The role entity to be checked for permissions.
     * @param permissions A collection of permission identifiers to check against.
     * @return True if the role entity has at least one of the specified permissions, otherwise false.
     */
    fun hasRoleAnyPermissions(entity: RoleEntity, permissions: Collection<String>): Boolean

    /**
     * Checks if a role identified by its unique identifier or name has at least one of the specified permissions.
     *
     * @param idOrName The unique identifier or name of the role.
     * @param permissions A collection of permission names to check.
     * @return `true` if the role has any of the specified permissions, otherwise `false`.
     */
    fun hasRoleAnyPermissions(idOrName: String, permissions: Collection<String>): Boolean

    /**
     * Verifies if the given role, identified by its unique ID, possesses all the specified permissions.
     *
     * @param id The unique identifier of the role.
     * @param permissions A collection of permissions to check against the role.
     * @return True if the role has all the specified permissions, otherwise false.
     */
    fun hasRoleAllPermissions(id: UUID, permissions: Collection<String>): Boolean

    /**
     * Checks if the provided role entity has all the specified permissions.
     *
     * @param entity The role entity being evaluated.
     * @param permissions A collection of permissions to check against the role entity.
     * @return True if the role entity has all the specified permissions, otherwise false.
     */
    fun hasRoleAllPermissions(entity: RoleEntity, permissions: Collection<String>): Boolean

    /**
     * Verifies if the given role, identified by its unique identifier or name, possesses all the specified permissions.
     *
     * @param idOrName The unique identifier or name of the role.
     * @param permissions A collection of permissions to check against the role.
     * @return True if the role has all the specified permissions, otherwise false.
     */
    fun hasRoleAllPermissions(idOrName: String, permissions: Collection<String>): Boolean

    /**
     * Retrieves the set of permissions associated with a specific role.
     *
     * @param id The unique identifier of the role for which permissions are to be retrieved.
     * @return A set of RolePermissionEntity objects representing the permissions linked to the specified role.
     */
    fun getRolePermissions(id: UUID): Set<RolePermissionEntity>

    /**
     * Retrieves the set of permissions associated with a given role.
     *
     * @param entity The role entity for which permissions are being retrieved.
     * @return A set of RolePermissionEntity objects representing the permissions linked to the specified role.
     */
    fun getRolePermissions(entity: RoleEntity): Set<RolePermissionEntity>

    /**
     * Retrieves the set of permissions associated with a role identified by its unique identifier or name.
     *
     * @param idOrName The unique identifier or name of the role for which permissions are to be retrieved.
     * @return A set of RolePermissionEntity objects representing the permissions linked to the specified role.
     */
    fun getRolePermissions(idOrName: String): Set<RolePermissionEntity>

    /**
     * Resolves the full set of permissions effectively granted to a role, i.e., its own enabled
     * permissions plus permissions inherited from its assigned templates, the groups it belongs to,
     * and its parent roles (recursively).
     *
     * @param id The unique identifier of the role.
     * @return The set of [PermissionEntity] instances effectively granted to the role.
     */
    fun getEffectiveRolePermissions(id: UUID): Set<PermissionEntity>

    /**
     * Resolves the full set of permissions effectively granted to a role, i.e., its own enabled
     * permissions plus permissions inherited from its assigned templates, the groups it belongs to,
     * and its parent roles (recursively).
     *
     * @param entity The role entity.
     * @return The set of [PermissionEntity] instances effectively granted to the role.
     */
    fun getEffectiveRolePermissions(entity: RoleEntity): Set<PermissionEntity>

    /**
     * Resolves the full set of permissions effectively granted to a role, i.e., its own enabled
     * permissions plus permissions inherited from its assigned templates, the groups it belongs to,
     * and its parent roles (recursively).
     *
     * @param idOrName The unique identifier or name of the role.
     * @return The set of [PermissionEntity] instances effectively granted to the role.
     */
    fun getEffectiveRolePermissions(idOrName: String): Set<PermissionEntity>

    /**
     * Checks whether a role effectively has the specified permission, considering its own
     * permissions plus everything inherited from templates, groups, and parent roles.
     *
     * @param id The unique identifier of the role.
     * @param permission The name of the permission to check.
     * @return `true` if the role effectively has the permission, otherwise `false`.
     */
    fun hasEffectiveRolePermission(id: UUID, permission: String): Boolean

    /**
     * Checks whether a role effectively has the specified permission, considering its own
     * permissions plus everything inherited from templates, groups, and parent roles.
     *
     * @param entity The role entity to check.
     * @param permission The name of the permission to check.
     * @return `true` if the role effectively has the permission, otherwise `false`.
     */
    fun hasEffectiveRolePermission(entity: RoleEntity, permission: String): Boolean

    /**
     * Checks whether a role effectively has the specified permission, considering its own
     * permissions plus everything inherited from templates, groups, and parent roles.
     *
     * @param idOrName The unique identifier or name of the role.
     * @param permission The name of the permission to check.
     * @return `true` if the role effectively has the permission, otherwise `false`.
     */
    fun hasEffectiveRolePermission(idOrName: String, permission: String): Boolean
}
