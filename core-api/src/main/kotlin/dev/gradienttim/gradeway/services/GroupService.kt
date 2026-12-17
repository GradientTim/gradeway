/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.group.GroupPermissionEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RoleGroupEntity
import dev.gradienttim.gradeway.event.EventCancelledError
import dev.gradienttim.gradeway.services.shared.SharedPermissionService
import dev.gradienttim.gradeway.spec.GroupCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.jdbc.SizedIterable
import java.util.*

/**
 * Service class for managing group entities and their associated operations.
 *
 * This class provides functionality for creating, updating, deleting, and retrieving group entities.
 * It also includes methods to manage associations between groups and roles and to set specific
 * properties for groups, such as their names and default weights.
 */
interface GroupService : SharedPermissionService<GroupEntity, GroupPermissionEntity> {
    /**
     * Creates a new group entity with the specified name and optional custom configuration.
     *
     * @param actor The actor performing the operation.
     * @param name The name of the group to be created. It must be unique and non-empty.
     * @param builder Configures further properties of the group before it is created.
     * @return A `GradewayResult` instance containing a `CreateGroupError` if there was an error during creation,
     *         or the successfully created `GroupEntity` object.
     */
    fun create(
        actor: Actor,
        name: String,
        builder: GroupCreateSpec.() -> Unit,
    ): GradewayResult<GroupEntity, CreateGroupError>

    /**
     * Creates a group without configuring further properties.
     *
     * @see create
     */
    fun create(
        actor: Actor,
        name: String,
    ): GradewayResult<GroupEntity, CreateGroupError> = create(actor, name) {}

    /**
     * Creates a group with the properties of [spec], which is copied and not modified.
     *
     * @see create
     */
    fun create(
        actor: Actor,
        spec: GroupCreateSpec,
    ): GradewayResult<GroupEntity, CreateGroupError> = create(actor, spec.name) {
        defaultWeight = spec.defaultWeight
    }

    /**
     * Deletes a group entity identified by the provided UUID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the group to be deleted.
     * @return A `GradewayResult` instance containing a `DeleteGroupError` if the deletion fails,
     *         or `Unit` if the operation is successful.
     */
    fun delete(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, DeleteGroupError>

    /**
     * Deletes the specified group entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The `GroupEntity` instance to be deleted.
     * @return A `GradewayResult` containing a `DeleteGroupError` if the deletion fails,
     *         or `Unit` if the operation is successful.
     */
    fun delete(
        actor: Actor,
        entity: GroupEntity,
    ): GradewayResult<Unit, DeleteGroupError>

    /**
     * Deletes a group entity identified by its name or unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The name or unique identifier of the group to delete. It must be a non-empty string.
     * @return A `GradewayResult` instance containing a `DeleteGroupError` if the deletion fails,
     *         or `Unit` if the operation is successful.
     */
    fun delete(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, DeleteGroupError>

    /**
     * Updates the name of a group entity identified by the given UUID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the group whose name is to be updated.
     * @param name The new name to be assigned to the group. It must be unique and non-empty.
     * @return A `GradewayResult` instance containing a `SetNameError` if there is a failure during the operation,
     *         or `Unit` if the name is successfully updated.
     */
    fun setName(
        actor: Actor,
        id: UUID,
        name: String,
    ): GradewayResult<Unit, SetNameError>

    /**
     * Updates the name of the specified group entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The `GroupEntity` instance whose name is to be updated.
     * @param name The new name to be assigned to the group. It must be unique and non-empty.
     * @return A `GradewayResult` instance containing a `SetNameError` if the operation fails,
     *         or `Unit` if the name is successfully updated.
     */
    fun setName(
        actor: Actor,
        entity: GroupEntity,
        name: String,
    ): GradewayResult<Unit, SetNameError>

    /**
     * Updates the name of a group entity identified by its name or unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param idOrName A string representing the name or unique identifier of the group. It must be non-empty.
     * @param name The new name to be assigned to the group. It must be unique and non-empty.
     * @return A `GradewayResult` instance containing a `SetNameError` if the operation fails, or `Unit` if the name is successfully updated.
     */
    fun setName(
        actor: Actor,
        idOrName: String,
        name: String,
    ): GradewayResult<Unit, SetNameError>

    /**
     * Sets the default weight for a group entity identified by the given UUID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the group for which the default weight is to be set.
     * @param defaultWeight The default weight value to be assigned to the group.
     * @return A `GradewayResult` instance containing a `SetDefaultWeightError` if an error occurs during the operation,
     *         or `Unit` if the default weight is successfully set.
     */
    fun setDefaultWeight(
        actor: Actor,
        id: UUID,
        defaultWeight: Int,
    ): GradewayResult<Unit, SetDefaultWeightError>

    /**
     * Sets the default weight for a given group entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The `GroupEntity` instance whose default weight is to be set.
     * @param defaultWeight The default weight value to assign to the group.
     * @return A `GradewayResult` containing a `SetDefaultWeightError` if an error occurs during the operation,
     *         or `Unit` if the default weight is successfully set.
     */
    fun setDefaultWeight(
        actor: Actor,
        entity: GroupEntity,
        defaultWeight: Int,
    ): GradewayResult<Unit, SetDefaultWeightError>

    /**
     * Sets the default weight for a group entity identified by its name or unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param idOrName A string representing the name or unique identifier of the group. It must be non-empty.
     * @param defaultWeight The default weight value to assign to the group entity.
     * @return A `GradewayResult` containing a `SetDefaultWeightError` if an error occurs during the operation,
     *         or `Unit` if the default weight is successfully set.
     */
    fun setDefaultWeight(
        actor: Actor,
        idOrName: String,
        defaultWeight: Int,
    ): GradewayResult<Unit, SetDefaultWeightError>

    /**
     * Retrieves a group entity based on its unique identifier.
     *
     * @param id The unique identifier of the group to retrieve.
     * @return The `GroupEntity` instance associated with the specified UUID, or `null` if no group is found.
     */
    fun findById(id: UUID): GroupEntity?

    /**
     * Retrieves a group entity based on its unique identifier or name.
     *
     * @param value A string representing the unique identifier (UUID) or name of the group.
     *              It must be a non-empty value.
     * @return The `GroupEntity` associated with the given identifier or name, or `null` if no match is found.
     */
    fun findByIdOrName(value: String): GroupEntity?

    /**
     * Retrieves a list of `GroupEntity` instances based on the specified criteria.
     *
     * @param where An optional lambda function that returns a filtering condition represented as an `Op<Boolean>`.
     *              If null, no filtering will be applied.
     * @param orderBy A set of pairs consisting of an `Expression` and a `SortOrder` to define the sorting order
     *                of the resulting list. Defaults to an empty set, meaning no specific sorting is applied.
     * @param limit The maximum number of `GroupEntity` instances to retrieve. Defaults to 20.
     * @return A `SizedIterable` containing the list of retrieved `GroupEntity` instances.
     */
    fun list(
        where: (() -> Op<Boolean>)? = null,
        orderBy: Set<Pair<Expression<*>, SortOrder>> = emptySet(),
        limit: Int = 20
    ): SizedIterable<GroupEntity>

    /**
     * Retrieves up to 20 groups, without filtering or ordering them.
     *
     * @see list
     */
    fun list(): SizedIterable<GroupEntity> = list(null)

    /**
     * Retrieves up to [limit] groups, without filtering or ordering them.
     *
     * @see list
     */
    fun list(limit: Int): SizedIterable<GroupEntity> = list(null, emptySet(), limit)

    /**
     * Associates a role with a group by their respective unique identifiers.
     *
     * @param actor The actor performing the operation.
     * @param groupId The unique identifier of the group to which the role will be added.
     * @param roleId The unique identifier of the role to be added to the group.
     * @return A `GradewayResult` instance containing an `AddTargetError` if an error occurs during the operation,
     *         or the resulting `RoleGroupEntity` if the association is successful.
     */
    fun addRoleToGroup(
        actor: Actor,
        groupId: UUID,
        roleId: UUID,
    ): GradewayResult<RoleGroupEntity, AddTargetError>

    /**
     * Associates a role with a group, linking them together in the system.
     *
     * @param actor The actor performing the operation.
     * @param groupId The unique identifier of the group to which the role will be added.
     * @param role The role entity to be added to the specified group.
     * @return A `GradewayResult` containing `RoleGroupEntity` if the operation is successful,
     *         or `AddTargetError` if there is an error during the process.
     */
    fun addRoleToGroup(
        actor: Actor,
        groupId: UUID,
        role: RoleEntity,
    ): GradewayResult<RoleGroupEntity, AddTargetError>

    /**
     * Associates a role with a group identified by its ID or name.
     *
     * This method assigns the specified role to a group, identified by either its unique ID or name.
     * If the operation is successful, the updated RoleGroupEntity is returned.
     * In case of an error, an instance of AddTargetError is returned.
     *
     * @param actor The actor performing the operation.
     * @param groupIdOrName The unique identifier or name of the group to which the role should be added.
     * @param roleId The unique identifier of the role to be assigned to the group.
     * @return Either an AddTargetError indicating a failure, or a RoleGroupEntity representing the updated group.
     */
    fun addRoleToGroup(
        actor: Actor,
        groupIdOrName: String,
        roleId: UUID,
    ): GradewayResult<RoleGroupEntity, AddTargetError>

    /**
     * Adds a role to a specified group by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param groupIdOrName The unique identifier or name of the group to which the role will be added.
     * @param role The role entity to be added to the group.
     * @return Either an error of type AddTargetError if the operation fails, or the updated RoleGroupEntity if successful.
     */
    fun addRoleToGroup(
        actor: Actor,
        groupIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<RoleGroupEntity, AddTargetError>

    /**
     * Associates a role with a specified group.
     *
     * @param actor The actor performing the operation.
     * @param group The group entity to which the role will be added.
     * @param roleId The unique identifier of the role to be added to the group.
     * @return Either an error of type AddTargetError if the operation fails, or a RoleGroupEntity representing the association if successful.
     */
    fun addRoleToGroup(
        actor: Actor,
        group: GroupEntity,
        roleId: UUID,
    ): GradewayResult<RoleGroupEntity, AddTargetError>

    /**
     * Associates a specified role with a specified group.
     *
     * @param actor The actor performing the operation.
     * @param group the group to which the role is being added
     * @param role the role that is being added to the group
     * @return either an error of type AddTargetError in case of failure or the resulting RoleGroupEntity if the operation succeeds
     */
    fun addRoleToGroup(
        actor: Actor,
        group: GroupEntity,
        role: RoleEntity,
    ): GradewayResult<RoleGroupEntity, AddTargetError>

    /**
     * Removes a role from a specified group.
     *
     * @param actor The actor performing the operation.
     * @param groupId The unique identifier of the group from which the role will be removed.
     * @param roleId The unique identifier of the role to be removed.
     * @return Either a RemoveTargetError if the removal operation fails, or Unit if the operation is successful.
     */
    fun removeRoleFromGroup(
        actor: Actor,
        groupId: UUID,
        roleId: UUID,
    ): GradewayResult<Unit, RemoveTargetError>

    /**
     * Removes a specified role from a group identified by its unique ID.
     *
     * @param actor The actor performing the operation.
     * @param groupId The unique identifier of the group from which the role will be removed.
     * @param role The role entity to be removed from the group.
     * @return A `GradewayResult` type that contains a RemoveTargetError on failure or Unit on success.
     */
    fun removeRoleFromGroup(
        actor: Actor,
        groupId: UUID,
        role: RoleEntity,
    ): GradewayResult<Unit, RemoveTargetError>

    /**
     * Removes a role from a specified group.
     *
     * @param actor The actor performing the operation.
     * @param groupIdOrName The identifier or name of the group from which the role should be removed.
     * @param roleId The unique identifier of the role to be removed.
     * @return A `GradewayResult` containing a `RemoveTargetError` if the operation fails, or `Unit` if the role is successfully removed.
     */
    fun removeRoleFromGroup(
        actor: Actor,
        groupIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Unit, RemoveTargetError>

    /**
     * Removes a specific role from a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param groupIdOrName The unique identifier or name of the group from which the role will be removed.
     * @param role The role entity to be removed from the group.
     * @return A `GradewayResult` containing a `RemoveTargetError` if the operation fails, or `Unit` if the role is successfully removed.
     */
    fun removeRoleFromGroup(
        actor: Actor,
        groupIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Unit, RemoveTargetError>

    /**
     * Removes a role with the specified roleId from the given group.
     *
     * @param actor The actor performing the operation.
     * @param group the group entity from which the role is to be removed
     * @param roleId the unique identifier of the role to be removed
     * @return either a RemoveTargetError in case of a failure or Unit on successful removal
     */
    fun removeRoleFromGroup(
        actor: Actor,
        group: GroupEntity,
        roleId: UUID,
    ): GradewayResult<Unit, RemoveTargetError>

    /**
     * Removes the specified role from the given group.
     *
     * This method performs the operation of detaching a role from a group.
     * It ensures the role is no longer associated with the group and
     * returns the result of the operation.
     *
     * @param actor The actor performing the operation.
     * @param group The group entity from which the role should be removed.
     * @param role The role entity that needs to be removed from the group.
     * @return Either a RemoveTargetError if the operation fails, or Unit if it succeeds.
     */
    fun removeRoleFromGroup(
        actor: Actor,
        group: GroupEntity,
        role: RoleEntity,
    ): GradewayResult<Unit, RemoveTargetError>

    sealed interface CreateGroupError {
        object Cancelled : CreateGroupError, EventCancelledError
        object InvalidName : CreateGroupError
        data class Unexpected(val throwable: Throwable) : CreateGroupError
    }

    sealed interface DeleteGroupError {
        object Cancelled : DeleteGroupError, EventCancelledError
        object EntityNotFound : DeleteGroupError
        data class Unexpected(val throwable: Throwable) : DeleteGroupError
    }

    sealed interface SetNameError {
        object Cancelled : SetNameError, EventCancelledError
        object EntityNotFound : SetNameError
        object NameAlreadySet : SetNameError
        object InvalidName : SetNameError
        data class Unexpected(val throwable: Throwable) : SetNameError
    }

    sealed interface SetDefaultWeightError {
        object Cancelled : SetDefaultWeightError, EventCancelledError
        object EntityNotFound : SetDefaultWeightError
        object WeightAlreadySet : SetDefaultWeightError
        data class Unexpected(val throwable: Throwable) : SetDefaultWeightError
    }

    sealed interface AddTargetError {
        object Cancelled : AddTargetError, EventCancelledError
        object EntityNotFound : AddTargetError
        object TargetNotFound : AddTargetError
        object AlreadyInGroup : AddTargetError
        data class Unexpected(val throwable: Throwable) : AddTargetError
    }

    sealed interface RemoveTargetError {
        object Cancelled : RemoveTargetError, EventCancelledError
        object EntityNotFound : RemoveTargetError
        object TargetNotFound : RemoveTargetError
        object NotInGroup : RemoveTargetError
        data class Unexpected(val throwable: Throwable) : RemoveTargetError
    }
}
