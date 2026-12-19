/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.event.EventCancelledError
import dev.gradienttim.gradeway.query.Repository
import dev.gradienttim.gradeway.services.permission.*
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import java.util.*

/**
 * Service interface for managing permissions within a system.
 *
 * This service defines methods and behaviors for handling permissions
 * in relation to roles and players. It provides structured types to
 * represent errors that can occur during permission operations such as
 * setting, unsetting, or clearing permissions.
 */
interface PermissionService : TemplatePermissionService, RolePermissionService, PlayerPermissionService,
    GroupPermissionService, PermissionInspectionService, Repository<PermissionEntity> {
    /**
     * Creates a new permission entity with the given value and type.
     *
     * @param actor The actor performing the operation.
     * @param value The string value representing the permission.
     * @param type The type of the permission.
     * @return Either a `CreatePermissionError` if the creation fails, or the created `PermissionEntity`.
     */
    fun createPermission(
        actor: Actor,
        value: String,
        type: PermissionEntity.Type,
    ): GradewayResult<PermissionEntity, CreatePermissionError>

    /**
     * Creates a new permission entity of the type [PermissionEntity.Type.EQUALS].
     *
     * @see createPermission
     */
    fun createPermission(
        actor: Actor,
        value: String,
    ): GradewayResult<PermissionEntity, CreatePermissionError> =
        createPermission(actor, value, PermissionEntity.Type.EQUALS)

    /**
     * Deletes a permission entity identified by the given UUID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier (UUID) of the permission entity to be deleted.
     * @return Either a `DeletePermissionError` if the deletion fails, or `Unit` if the operation succeeds.
     */
    fun deletePermission(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, DeletePermissionError>

    /**
     * Deletes the given permission entity from the system.
     *
     * @param actor The actor performing the operation.
     * @param entity The permission entity to be deleted.
     * @return Either a `DeletePermissionError` if the deletion fails, or `Unit` if the operation succeeds.
     */
    fun deletePermission(
        actor: Actor,
        entity: PermissionEntity,
    ): GradewayResult<Unit, DeletePermissionError>

    /**
     * Deletes a permission entity identified by the provided string, which can represent either the
     * unique identifier (UUID) of the entity or its value.
     *
     * @param actor The actor performing the operation.
     * @param idOrValue The unique identifier (UUID) or the value associated with the permission entity to be deleted.
     * @return Either a [DeletePermissionError] if the deletion fails or [Unit] if the operation succeeds.
     */
    fun deletePermission(
        actor: Actor,
        idOrValue: String,
    ): GradewayResult<Unit, DeletePermissionError>

    /**
     * Updates the value of a permission entity identified by the given UUID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier (UUID) of the permission entity to be updated.
     * @param value The new value to be set for the permission entity.
     * @return Either an [UpdatePermissionValueError] if the update operation fails, or a [Boolean] indicating
     *         success (`true`) or failure (`false`) of the update.
     */
    fun updatePermissionValue(
        actor: Actor,
        id: UUID,
        value: String,
    ): GradewayResult<Boolean, UpdatePermissionValueError>

    /**
     * Updates the value of the given permission entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The permission entity whose value is to be updated.
     * @param value The new value to assign to the permission entity.
     * @return Either an [UpdatePermissionValueError] if the update operation fails,
     *         or a [Boolean] indicating success (`true`) or failure (`false`) of the update.
     */
    fun updatePermissionValue(
        actor: Actor,
        entity: PermissionEntity,
        value: String,
    ): GradewayResult<Boolean, UpdatePermissionValueError>

    /**
     * Updates the value of a permission entity identified by either its unique identifier (UUID)
     * or its current value.
     *
     * @param actor The actor performing the operation.
     * @param idOrValue A string representing either the unique identifier (UUID) or the current
     *                  value of the permission entity to be updated.
     * @param value The new value to set for the permission entity.
     * @return Either an [UpdatePermissionValueError] if the update operation fails, or a
     *         [Boolean] indicating success (`true`) or failure (`false`) of the update.
     */
    fun updatePermissionValue(
        actor: Actor,
        idOrValue: String,
        value: String,
    ): GradewayResult<Boolean, UpdatePermissionValueError>

    /**
     * Updates the type of permission entity identified by the given unique identifier (UUID).
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier (UUID) of the permission entity whose type is to be updated.
     * @param type The new type to assign to the permission entity.
     * @return Either an [UpdatePermissionTypeError] if the update operation fails, or a [Boolean]
     *         indicating success (`true`) or failure (`false`) of the update.
     */
    fun updatePermissionType(
        actor: Actor,
        id: UUID,
        type: PermissionEntity.Type,
    ): GradewayResult<Boolean, UpdatePermissionTypeError>

    /**
     * Updates the type of the given permission entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The permission entity whose type is to be updated.
     * @param type The new type to assign to the permission entity.
     * @return Either an [UpdatePermissionTypeError] if the update operation fails,
     *         or a [Boolean] indicating success (`true`) or failure (`false`) of the update.
     */
    fun updatePermissionType(
        actor: Actor,
        entity: PermissionEntity,
        type: PermissionEntity.Type,
    ): GradewayResult<Boolean, UpdatePermissionTypeError>

    /**
     * Updates the type of permission entity identified by either its unique identifier (UUID)
     * or its current value.
     *
     * @param actor The actor performing the operation.
     * @param idOrValue A string representing either the unique identifier (UUID) or the current
     *                  value of the permission entity whose type is to be updated.
     * @param type The new type to assign to the permission entity.
     * @return Either an [UpdatePermissionTypeError] if the update operation fails, or a [Boolean]
     *         indicating success (`true`) or failure (`false`) of the update.
     */
    fun updatePermissionType(
        actor: Actor,
        idOrValue: String,
        type: PermissionEntity.Type,
    ): GradewayResult<Boolean, UpdatePermissionTypeError>

    /**
     * Retrieves a permission entity based on its unique identifier (UUID).
     *
     * @param id The unique identifier (UUID) of the permission entity to be retrieved.
     * @return The `PermissionEntity` if found, or `null` if no entity exists with the given ID.
     */
    fun findPermissionById(id: UUID): PermissionEntity?

    /**
     * Finds a permission entity by its value.
     *
     * @param value The string value of the permission to search for.
     * @return The `PermissionEntity` if found, or `null` if no entity with the given value exists.
     */
    fun findPermissionByValue(value: String): PermissionEntity?

    /**
     * Finds a permission entity based on its unique identifier or string value.
     *
     * @param value A string representing either the unique identifier (UUID) or the value
     *              of the permission entity to be searched for.
     * @return The `PermissionEntity` if found, or `null` if no entity matches the given identifier or value.
     */
    fun findPermissionByIdOrValue(value: String): PermissionEntity?

    sealed interface CreatePermissionError {
        object Cancelled : CreatePermissionError, EventCancelledError
        object AlreadyExists : CreatePermissionError
        object InvalidValue : CreatePermissionError
        data class Unexpected(val throwable: Throwable) : CreatePermissionError
    }

    sealed interface DeletePermissionError {
        object Cancelled : DeletePermissionError, EventCancelledError
        object EntityNotFound : DeletePermissionError
        data class Unexpected(val throwable: Throwable) : DeletePermissionError
    }

    sealed interface UpdatePermissionValueError {
        object Cancelled : UpdatePermissionValueError, EventCancelledError
        object EntityNotFound : UpdatePermissionValueError
        object ValueAlreadySet : UpdatePermissionValueError
        object InvalidValue : UpdatePermissionValueError
        data class Unexpected(val throwable: Throwable) : UpdatePermissionValueError
    }

    sealed interface UpdatePermissionTypeError {
        object Cancelled : UpdatePermissionTypeError, EventCancelledError
        object EntityNotFound : UpdatePermissionTypeError
        object TypeAlreadySet : UpdatePermissionTypeError
        data class Unexpected(val throwable: Throwable) : UpdatePermissionTypeError
    }

    sealed interface CreateTemplateError {
        object Cancelled : CreateTemplateError, EventCancelledError
        object InvalidName : CreateTemplateError
        data class Unexpected(val throwable: Throwable) : CreateTemplateError
    }

    sealed interface DeleteTemplateError {
        object Cancelled : DeleteTemplateError, EventCancelledError
        object EntityNotFound : DeleteTemplateError
        data class Unexpected(val throwable: Throwable) : DeleteTemplateError
    }

    sealed interface SetNameTemplateError {
        object Cancelled : SetNameTemplateError, EventCancelledError
        object EntityNotFound : SetNameTemplateError
        object InvalidName : SetNameTemplateError
        object NameAlreadySet : SetNameTemplateError
        data class Unexpected(val throwable: Throwable) : SetNameTemplateError
    }

    sealed interface SetAssignedToTemplateError {
        object Cancelled : SetAssignedToTemplateError, EventCancelledError
        object EntityNotFound : SetAssignedToTemplateError
        object AlreadyAssignedTo : SetAssignedToTemplateError
        data class Unexpected(val throwable: Throwable) : SetAssignedToTemplateError
    }

    sealed interface AddPermissionToTemplateError {
        object Cancelled : AddPermissionToTemplateError, EventCancelledError
        object EntityNotFound : AddPermissionToTemplateError
        object TargetNotFound : AddPermissionToTemplateError
        object PermissionAlreadyExists : AddPermissionToTemplateError
        data class Unexpected(val throwable: Throwable) : AddPermissionToTemplateError
    }

    sealed interface RemovePermissionFromTemplateError {
        object Cancelled : RemovePermissionFromTemplateError, EventCancelledError
        object EntityNotFound : RemovePermissionFromTemplateError
        object TargetNotFound : RemovePermissionFromTemplateError
        object PermissionNotExists : RemovePermissionFromTemplateError
        data class Unexpected(val throwable: Throwable) : RemovePermissionFromTemplateError
    }

    sealed interface ClearPermissionsFromTemplateError {
        object Cancelled : ClearPermissionsFromTemplateError, EventCancelledError
        object EntityNotFound : ClearPermissionsFromTemplateError
        data class Unexpected(val throwable: Throwable) : ClearPermissionsFromTemplateError
    }

    sealed interface LinkTemplateError {
        object Cancelled : LinkTemplateError, EventCancelledError
        object TargetNotFound : LinkTemplateError
        object TemplateNotFound : LinkTemplateError
        object AlreadyLinked : LinkTemplateError
        object WrongAssignedTo : LinkTemplateError
        data class Unexpected(val throwable: Throwable) : LinkTemplateError
    }

    sealed interface UnlinkTemplateError {
        object Cancelled : UnlinkTemplateError, EventCancelledError
        object TargetNotFound : UnlinkTemplateError
        object TemplateNotFound : UnlinkTemplateError
        object NotLinked : UnlinkTemplateError
        data class Unexpected(val throwable: Throwable) : UnlinkTemplateError
    }

    sealed interface ApplyTemplateError {
        object Cancelled : ApplyTemplateError, EventCancelledError
        object TargetNotFound : ApplyTemplateError
        object TemplateNotFound : ApplyTemplateError
        object WrongAssignedTo : ApplyTemplateError
        data class Unexpected(val throwable: Throwable) : ApplyTemplateError
    }

    sealed interface RevokeTemplateError {
        object Cancelled : RevokeTemplateError, EventCancelledError
        object TargetNotFound : RevokeTemplateError
        object TemplateNotFound : RevokeTemplateError
        data class Unexpected(val throwable: Throwable) : RevokeTemplateError
    }

    sealed interface SetPermissionError {
        object Cancelled : SetPermissionError, EventCancelledError
        object EntityNotFound : SetPermissionError
        object PermissionAlreadyEnabled : SetPermissionError
        object PermissionAlreadyDisabled : SetPermissionError
        object InvalidValue : SetPermissionError
        data class Unexpected(val throwable: Throwable) : SetPermissionError
    }

    sealed interface BulkSetPermissionError {
        object Cancelled : BulkSetPermissionError, EventCancelledError
        object EntityNotFound : BulkSetPermissionError
        object InvalidValue : BulkSetPermissionError
        data class Unexpected(val throwable: Throwable) : BulkSetPermissionError
    }

    sealed interface UnsetPermissionError {
        object Cancelled : UnsetPermissionError, EventCancelledError
        object EntityNotFound : UnsetPermissionError
        object PermissionNotFound : UnsetPermissionError
        data class Unexpected(val throwable: Throwable) : UnsetPermissionError
    }

    sealed interface BulkUnsetPermissionError {
        object Cancelled : BulkUnsetPermissionError, EventCancelledError
        object EntityNotFound : BulkUnsetPermissionError
        data class Unexpected(val throwable: Throwable) : BulkUnsetPermissionError
    }

    sealed interface ClearPermissionsError {
        object Cancelled : ClearPermissionsError, EventCancelledError
        object EntityNotFound : ClearPermissionsError
        data class Unexpected(val throwable: Throwable) : ClearPermissionsError
    }
}
