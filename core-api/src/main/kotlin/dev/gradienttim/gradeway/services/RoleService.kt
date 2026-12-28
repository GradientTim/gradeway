/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.role.RoleAttributeEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RoleParentEntity
import dev.gradienttim.gradeway.event.EventCancelledError
import dev.gradienttim.gradeway.query.Repository
import dev.gradienttim.gradeway.services.permission.PermissionInspectionService.PermissionEntries
import dev.gradienttim.gradeway.spec.RoleCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import java.util.*

/**
 * Service interface for managing role entities. It defines operations for creating, updating,
 * retrieving, and deleting roles, along with checks for their existence.
 */
interface RoleService : Repository<RoleEntity> {
  /**
   * Creates a new role with the specified name.
   *
   * @param actor The actor performing the operation.
   * @param name The name of the role to be created.
   * @param builder Configures further properties of the role before it is created.
   * @return An instance of [GradewayResult] containing [CreateRoleError] if the creation fails, or
   *   the created role if the creation succeeds.
   */
  fun create(
    actor: Actor,
    name: String,
    builder: RoleCreateSpec.() -> Unit,
  ): GradewayResult<RoleEntity, CreateRoleError>

  /**
   * Creates a role without configuring further properties.
   *
   * @see create
   */
  fun create(
    actor: Actor,
    name: String,
  ): GradewayResult<RoleEntity, CreateRoleError> = create(actor, name) {}

  /**
   * Creates a role with the properties of [spec], which is copied and not modified.
   *
   * @see create
   */
  fun create(
    actor: Actor,
    spec: RoleCreateSpec,
  ): GradewayResult<RoleEntity, CreateRoleError> =
    create(actor, spec.name) {
      weight = spec.weight
      isDefault = spec.isDefault
    }

  /**
   * Creates a new role with the same permissions, attributes, parents, groups, permission
   * templates, and weight as an existing one.
   *
   * Players, track stages, children, and the default flag are not copied. Either everything is
   * copied or no role is created. The events for creating a role and for everything added to it are
   * fired as usual, and canceling any of them cancels the whole operation.
   *
   * @param actor The actor performing the operation.
   * @param source The role to copy.
   * @param name The name of the new role.
   * @return An instance of [GradewayResult] containing [CloneRoleError] if the operation fails, or
   *   the new role if it succeeds.
   */
  fun clone(
    actor: Actor,
    source: RoleEntity,
    name: String,
  ): GradewayResult<RoleEntity, CloneRoleError>

  /**
   * Creates a copy of the role identified by the given unique identifier.
   *
   * @see clone
   */
  fun clone(
    actor: Actor,
    sourceId: UUID,
    name: String,
  ): GradewayResult<RoleEntity, CloneRoleError>

  /**
   * Creates a copy of the role identified by its unique identifier or name.
   *
   * @see clone
   */
  fun clone(
    actor: Actor,
    sourceIdOrName: String,
    name: String,
  ): GradewayResult<RoleEntity, CloneRoleError>

  /**
   * Compares two roles.
   *
   * Permissions, attributes, and weight are compared as they are in effect, so what the roles
   * inherit is included. Parents, groups, and permission templates are only compared if they are
   * assigned to the roles directly.
   *
   * @param first The first role.
   * @param second The second role.
   * @return What differs between the roles.
   * @see
   *   dev.gradienttim.gradeway.services.permission.PermissionInspectionService.diffRolePermissions
   */
  fun diff(first: RoleEntity, second: RoleEntity): RoleDiff

  /**
   * Compares the roles identified by the given unique identifiers.
   *
   * @return What differs between the roles, or `null` if one of them does not exist.
   * @see diff
   */
  fun diff(firstId: UUID, secondId: UUID): RoleDiff?

  /**
   * Deletes a role identified by the given unique identifier.
   *
   * @param actor The actor performing the operation.
   * @param id The unique identifier of the role to be deleted.
   * @return An instance of [GradewayResult] containing [DeleteRoleError] if the deletion fails, or
   *   [Unit] if the deletion is successful.
   */
  fun delete(
    actor: Actor,
    id: UUID,
  ): GradewayResult<Unit, DeleteRoleError>

  /**
   * Updates the weight of a role identified by the specified unique identifier.
   *
   * @param actor The actor performing the operation.
   * @param id The unique identifier of the role whose weight is to be updated.
   * @param weight The new weight to assign to the role.
   * @return An instance of [GradewayResult] containing [SetWeightError] if the update fails, or
   *   `true` if the update succeeds.
   */
  fun setWeight(
    actor: Actor,
    id: UUID,
    weight: Int,
  ): GradewayResult<Boolean, SetWeightError>

  /**
   * Updates the weight of the specified role entity.
   *
   * @param actor The actor performing the operation.
   * @param entity The role entity whose weight is to be updated.
   * @param weight The new weight to assign to the role entity.
   * @return An instance of [GradewayResult] containing [SetWeightError] if the update fails, or
   *   `true` if the update succeeds.
   */
  fun setWeight(
    actor: Actor,
    entity: RoleEntity,
    weight: Int,
  ): GradewayResult<Boolean, SetWeightError>

  /**
   * Updates the weight of a role identified by its unique identifier or name.
   *
   * @param actor The actor performing the operation.
   * @param idOrName The unique identifier or name of the role whose weight needs to be updated.
   * @param weight The new weight to assign to the role entity.
   * @return An instance of [GradewayResult] containing [SetWeightError] if the update fails, or
   *   `true` if the update succeeds.
   */
  fun setWeight(
    actor: Actor,
    idOrName: String,
    weight: Int,
  ): GradewayResult<Boolean, SetWeightError>

  /**
   * Resolves the effective weight of a role, i.e., its own explicitly configured weight if set,
   * otherwise the highest `defaultWeight` among the groups it belongs to, or `0` if neither is
   * available.
   *
   * @param id The unique identifier of the role.
   * @return The effective weight of the role.
   */
  fun getEffectiveWeight(id: UUID): Int

  /**
   * Resolves the effective weight of a role, i.e., its own explicitly configured weight if set,
   * otherwise the highest `defaultWeight` among the groups it belongs to, or `0` if neither is
   * available.
   *
   * @param entity The role entity.
   * @return The effective weight of the role.
   */
  fun getEffectiveWeight(entity: RoleEntity): Int

  /**
   * Resolves the effective weight of a role, i.e., its own explicitly configured weight if set,
   * otherwise the highest `defaultWeight` among the groups it belongs to, or `0` if neither is
   * available.
   *
   * @param idOrName The unique identifier or name of the role.
   * @return The effective weight of the role.
   */
  fun getEffectiveWeight(idOrName: String): Int

  /**
   * Updates the name of a role identified by the specified unique identifier.
   *
   * @param actor The actor performing the operation.
   * @param id The unique identifier of the role whose name is to be updated.
   * @param name The new name to assign to the role.
   * @return An instance of [GradewayResult] containing [SetNameError] if the update fails, or
   *   `true` if the update succeeds.
   */
  fun setName(
    actor: Actor,
    id: UUID,
    name: String,
  ): GradewayResult<Boolean, SetNameError>

  /**
   * Updates the name of the specified role entity.
   *
   * @param actor The actor performing the operation.
   * @param entity The role entity whose name is to be updated.
   * @param name The new name to assign to the role entity.
   * @return An instance of [GradewayResult] containing [SetNameError] if the update fails, or
   *   `true` if the update succeeds.
   */
  fun setName(
    actor: Actor,
    entity: RoleEntity,
    name: String,
  ): GradewayResult<Boolean, SetNameError>

  /**
   * Updates the name of the role identified by its current ID or name.
   *
   * @param actor The actor performing the operation.
   * @param idOrName The identifier or current name of the role whose name is to be updated.
   * @param name The new name to assign to the role.
   * @return An instance of [GradewayResult] containing [SetNameError] if the update fails, or
   *   `true` if the update succeeds.
   */
  fun setName(
    actor: Actor,
    idOrName: String,
    name: String,
  ): GradewayResult<Boolean, SetNameError>

  /**
   * Retrieves a role entity by its unique identifier.
   *
   * @param id The unique identifier of the role to be retrieved.
   * @return The [RoleEntity] associated with the specified identifier, or null if no such entity
   *   exists.
   */
  fun findById(id: UUID): RoleEntity?

  /**
   * Retrieves a role entity by its name.
   *
   * @param name The name of the role to be retrieved.
   * @return The [RoleEntity] associated with the specified name, or null if no such entity exists.
   */
  fun findByName(name: String): RoleEntity?

  /**
   * Retrieves a role entity by its identifier or name.
   *
   * @param value The identifier or name of the role to be retrieved.
   * @return The [RoleEntity] associated with the specified identifier or name, or null if no such
   *   entity exists.
   */
  fun findByIdOrName(value: String): RoleEntity?

  /**
   * Checks whether an entity with the specified unique identifier exists.
   *
   * @param id The unique identifier of the entity to check for existence.
   * @return `true` if an entity with the specified identifier exists, `false` otherwise.
   */
  fun existsById(id: UUID): Boolean

  /**
   * Checks whether an entity with the specified name exists.
   *
   * @param name The name of the entity to check for existence.
   * @return `true` if an entity with the specified name exists, `false` otherwise.
   */
  fun existsByName(name: String): Boolean

  /**
   * Checks whether a role entity with the specified identifier or name exists.
   *
   * @param value The identifier or name of the role entity to check for existence.
   * @return `true` if a role entity with the specified identifier or name exists, `false`
   *   otherwise.
   */
  fun existsByIdOrName(value: String): Boolean

  /**
   * Retrieves the default role that new players receive.
   *
   * If several roles are flagged as default, the one with the highest weight is returned, with ties
   * broken by name.
   *
   * @return The default [RoleEntity], or `null` if no default role is configured.
   */
  fun getDefaultRole(): RoleEntity?

  /**
   * Makes the specified role the default role, replacing any previous default role.
   *
   * @param actor The actor performing the operation.
   * @param role The role entity that should become the default role.
   * @return Either a `SetDefaultError` if the operation fails, or `Unit` if successful.
   */
  fun setDefault(
    actor: Actor,
    role: RoleEntity,
  ): GradewayResult<Unit, SetDefaultError>

  /**
   * Makes the role identified by its ID or name the default role, replacing any previous default
   * role.
   *
   * @param actor The actor performing the operation.
   * @param idOrName The identifier or name of the role that should become the default role.
   * @return Either a `SetDefaultError` if the operation fails, or `Unit` if successful.
   */
  fun setDefault(
    actor: Actor,
    idOrName: String,
  ): GradewayResult<Unit, SetDefaultError>

  /**
   * Retrieves every role flagged as default, ordered by weight (highest first), then by name.
   *
   * Only the first role is given to new players; see [getDefaultRole].
   *
   * @return The roles flagged as default, or an empty list if there are none.
   */
  fun getDefaultRoles(): List<RoleEntity>

  /**
   * Flags or unflags the specified role as default without touching any other role.
   *
   * Unlike [setDefault], other default roles stay flagged, so several roles can be flagged at once.
   *
   * @param actor The actor performing the operation.
   * @param role The role entity whose default flag should be changed.
   * @param isDefault Whether the role should be flagged as default.
   * @return Either a `SetDefaultFlagError` if the operation fails, or `Unit` if successful.
   */
  fun setDefaultFlag(
    actor: Actor,
    role: RoleEntity,
    isDefault: Boolean,
  ): GradewayResult<Unit, SetDefaultFlagError>

  /**
   * Flags or unflags the role identified by its ID or name as default without touching any other
   * role.
   *
   * @param actor The actor performing the operation.
   * @param idOrName The identifier or name of the role whose default flag should be changed.
   * @param isDefault Whether the role should be flagged as default.
   * @return Either a `SetDefaultFlagError` if the operation fails, or `Unit` if successful.
   */
  fun setDefaultFlag(
    actor: Actor,
    idOrName: String,
    isDefault: Boolean,
  ): GradewayResult<Unit, SetDefaultFlagError>

  /**
   * Clears the default role, so new players no longer receive a role automatically.
   *
   * @param actor The actor performing the operation.
   * @return Either a `ClearDefaultError` if the operation fails, or `Unit` if successful.
   */
  fun clearDefault(
    actor: Actor,
  ): GradewayResult<Unit, ClearDefaultError>

  /**
   * Adds an existing role as a parent of another role, so the child role inherits the parent's
   * attributes and permissions.
   *
   * @param actor The actor performing the operation.
   * @param role The role that will inherit from the parent.
   * @param parentId The unique identifier of the role to add as a parent.
   * @return Either an error of type [AddParentError] if the operation fails, or the created
   *   [RoleParentEntity] representing the relationship.
   */
  fun addParent(
    actor: Actor,
    role: RoleEntity,
    parentId: UUID,
  ): GradewayResult<RoleParentEntity, AddParentError>

  /**
   * Adds an existing role as a parent of another role, so the child role inherits the parent's
   * attributes and permissions.
   *
   * @param actor The actor performing the operation.
   * @param role The role that will inherit from the parent.
   * @param parent The role entity to add as a parent.
   * @return Either an error of type [AddParentError] if the operation fails, or the created
   *   [RoleParentEntity] representing the relationship.
   */
  fun addParent(
    actor: Actor,
    role: RoleEntity,
    parent: RoleEntity,
  ): GradewayResult<RoleParentEntity, AddParentError>

  /**
   * Adds an existing role as a parent of another role, identified by id or name, so the child role
   * inherits the parent's attributes and permissions.
   *
   * @param actor The actor performing the operation.
   * @param roleIdOrName The unique identifier or name of the role that will inherit from the
   *   parent.
   * @param parentId The unique identifier of the role to add as a parent.
   * @return Either an error of type [AddParentError] if the operation fails, or the created
   *   [RoleParentEntity] representing the relationship.
   */
  fun addParent(
    actor: Actor,
    roleIdOrName: String,
    parentId: UUID,
  ): GradewayResult<RoleParentEntity, AddParentError>

  /**
   * Adds an existing role as a parent of another role, identified by id or name, so the child role
   * inherits the parent's attributes and permissions.
   *
   * @param actor The actor performing the operation.
   * @param roleIdOrName The unique identifier or name of the role that will inherit from the
   *   parent.
   * @param parent The role entity to add as a parent.
   * @return Either an error of type [AddParentError] if the operation fails, or the created
   *   [RoleParentEntity] representing the relationship.
   */
  fun addParent(
    actor: Actor,
    roleIdOrName: String,
    parent: RoleEntity,
  ): GradewayResult<RoleParentEntity, AddParentError>

  /**
   * Adds an existing role as a child of another role, identified by id or name, so the new child
   * role inherits the parent's attributes and permissions.
   *
   * @param actor The actor performing the operation.
   * @param parentIdOrName The unique identifier or name of the role that will act as the parent.
   * @param childId The unique identifier of the role to add as a child.
   * @return Either an error of type [AddParentError] if the operation fails, or the created
   *   [RoleParentEntity] representing the relationship.
   */
  fun addChild(
    actor: Actor,
    parentIdOrName: String,
    childId: UUID,
  ): GradewayResult<RoleParentEntity, AddParentError>

  /**
   * Removes an existing parent-role relationship from a role.
   *
   * @param actor The actor performing the operation.
   * @param role The role to remove the parent from.
   * @param parentId The unique identifier of the parent role to remove.
   * @return Either an error of type [RemoveParentError] if the operation fails, or [Unit] if
   *   successful.
   */
  fun removeParent(
    actor: Actor,
    role: RoleEntity,
    parentId: UUID,
  ): GradewayResult<Unit, RemoveParentError>

  /**
   * Removes an existing parent-role relationship from a role.
   *
   * @param actor The actor performing the operation.
   * @param role The role to remove the parent from.
   * @param parent The parent role entity to remove.
   * @return Either an error of type [RemoveParentError] if the operation fails, or [Unit] if
   *   successful.
   */
  fun removeParent(
    actor: Actor,
    role: RoleEntity,
    parent: RoleEntity,
  ): GradewayResult<Unit, RemoveParentError>

  /**
   * Removes an existing parent-role relationship from a role, identified by id or name.
   *
   * @param actor The actor performing the operation.
   * @param roleIdOrName The unique identifier or name of the role to remove the parent from.
   * @param parentId The unique identifier of the parent role to remove.
   * @return Either an error of type [RemoveParentError] if the operation fails, or [Unit] if
   *   successful.
   */
  fun removeParent(
    actor: Actor,
    roleIdOrName: String,
    parentId: UUID,
  ): GradewayResult<Unit, RemoveParentError>

  /**
   * Removes an existing parent-role relationship from a role, identified by id or name.
   *
   * @param actor The actor performing the operation.
   * @param roleIdOrName The unique identifier or name of the role to remove the parent from.
   * @param parent The parent role entity to remove.
   * @return Either an error of type [RemoveParentError] if the operation fails, or [Unit] if
   *   successful.
   */
  fun removeParent(
    actor: Actor,
    roleIdOrName: String,
    parent: RoleEntity,
  ): GradewayResult<Unit, RemoveParentError>

  /**
   * Removes an existing parent-role relationship from a role, identified by id or name from the
   * parent's perspective.
   *
   * @param actor The actor performing the operation.
   * @param parentIdOrName The unique identifier or name of the role to remove the child from.
   * @param childId The unique identifier of the child role to remove.
   * @return Either an error of type [RemoveParentError] if the operation fails, or [Unit] if
   *   successful.
   */
  fun removeChild(
    actor: Actor,
    parentIdOrName: String,
    childId: UUID,
  ): GradewayResult<Unit, RemoveParentError>

  /** The differences between two roles. */
  data class RoleDiff(val first: RoleDiffSide, val second: RoleDiffSide) {
    val isEmpty: Boolean
      get() = first.weight == second.weight && first.hasNoEntries && second.hasNoEntries
  }

  /**
   * What only one of two compared roles has. An attribute that both have with a different value is
   * part of both sides.
   *
   * @property weight The effective weight of the role, even if it is the same for both.
   */
  data class RoleDiffSide(
    val weight: Int,
    val permissions: PermissionEntries,
    val attributes: List<RoleAttributeEntity>,
    val parents: List<RoleEntity>,
    val groups: List<GroupEntity>,
    val templates: List<PermissionTemplateEntity>,
  ) {
    /** Whether the role has nothing the other one doesn't have, ignoring the [weight]. */
    val hasNoEntries: Boolean
      get() =
        permissions.isEmpty &&
          attributes.isEmpty() &&
          parents.isEmpty() &&
          groups.isEmpty() &&
          templates.isEmpty()
  }

  sealed interface CreateRoleError {
    object Cancelled : CreateRoleError, EventCancelledError

    object EntityAlreadyExists : CreateRoleError

    object InvalidName : CreateRoleError

    data class Unexpected(val throwable: Throwable) : CreateRoleError
  }

  sealed interface CloneRoleError {
    object Cancelled : CloneRoleError, EventCancelledError

    object EntityNotFound : CloneRoleError

    object EntityAlreadyExists : CloneRoleError

    object InvalidName : CloneRoleError

    data class Unexpected(val throwable: Throwable) : CloneRoleError
  }

  sealed interface DeleteRoleError {
    object Cancelled : DeleteRoleError, EventCancelledError

    object EntityNotFound : DeleteRoleError

    data class Unexpected(val throwable: Throwable) : DeleteRoleError
  }

  sealed interface SetNameError {
    object Cancelled : SetNameError, EventCancelledError

    object EntityNotFound : SetNameError

    object InvalidName : SetNameError

    object NameAlreadySet : SetNameError

    object NameAlreadyExists : SetNameError

    data class Unexpected(val throwable: Throwable) : SetNameError
  }

  sealed interface SetWeightError {
    object Cancelled : SetWeightError, EventCancelledError

    object EntityNotFound : SetWeightError

    data class Unexpected(val throwable: Throwable) : SetWeightError
  }

  sealed interface SetDefaultError {
    object Cancelled : SetDefaultError, EventCancelledError

    object EntityNotFound : SetDefaultError

    object AlreadyDefault : SetDefaultError

    data class Unexpected(val throwable: Throwable) : SetDefaultError
  }

  sealed interface SetDefaultFlagError {
    object Cancelled : SetDefaultFlagError, EventCancelledError

    object EntityNotFound : SetDefaultFlagError

    object FlagAlreadySet : SetDefaultFlagError

    data class Unexpected(val throwable: Throwable) : SetDefaultFlagError
  }

  sealed interface ClearDefaultError {
    object Cancelled : ClearDefaultError, EventCancelledError

    object NoDefaultRole : ClearDefaultError

    data class Unexpected(val throwable: Throwable) : ClearDefaultError
  }

  sealed interface AddParentError {
    object Cancelled : AddParentError, EventCancelledError

    object EntityNotFound : AddParentError

    object TargetNotFound : AddParentError

    object SelfReference : AddParentError

    object AlreadyParent : AddParentError

    object CyclicRelation : AddParentError

    data class Unexpected(val throwable: Throwable) : AddParentError
  }

  sealed interface RemoveParentError {
    object Cancelled : RemoveParentError, EventCancelledError

    object EntityNotFound : RemoveParentError

    object TargetNotFound : RemoveParentError

    object NotParent : RemoveParentError

    data class Unexpected(val throwable: Throwable) : RemoveParentError
  }
}
