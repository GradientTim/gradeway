/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.reference

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.services.PermissionService
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import org.jetbrains.exposed.v1.jdbc.SizedIterable
import java.util.*

/**
 * Represents an interface for managing references to permission templates associated with an entity.
 *
 * This interface defines a structure to handle collections of permission templates, where each
 * template specifies a distinct configuration that governs access control or permissions for
 * entities. It provides efficient mechanisms for querying and iterating over these templates,
 * ensuring flexibility in managing them.
 *
 * @param TReference The type of the permission template references managed by this interface.
 */
interface PermissionTemplateReference<TReference> {
    /**
     * Represents a collection of permission templates associated with an entity.
     *
     * Each permission template defines a specific configuration or model that can
     * be used to manage permissions effectively. This property provides support
     * for lazy iteration and efficient querying of the contained templates.
     */
    val permissionTemplates: SizedIterable<TReference>

    /**
     * Links a permission template, identified by the specified unique identifier, to the current entity.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the permission template to be linked.
     * @return An instance of [GradewayResult], containing either a [PermissionService.LinkTemplateError] indicating
     *         the error that occurred during the operation, or [Unit] upon successful linking.
     */
    fun linkTemplate(actor: Actor, id: UUID): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links the specified permission template entity to the current entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The [PermissionTemplateEntity] instance representing the template to be linked.
     * @return A [GradewayResult] containing either a [PermissionService.LinkTemplateError] in case of a failure,
     *         or [Unit] upon successful linking.
     */
    fun linkTemplate(
        actor: Actor,
        entity: PermissionTemplateEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Removes the link between a permission template, identified by the specified unique identifier,
     * and the current entity.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the permission template to be unlinked.
     * @return An instance of [GradewayResult], containing either a [PermissionService.UnlinkTemplateError]
     *         indicating the reason for failure, or [Unit] upon successful removal.
     */
    fun unlinkTemplate(actor: Actor, id: UUID): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between the specified permission template entity and the current entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The [PermissionTemplateEntity] instance representing the template to be unlinked.
     * @return A [GradewayResult] containing a [PermissionService.UnlinkTemplateError] if the operation fails, or
     *         [Unit] if the removal was successful.
     */
    fun unlinkTemplate(
        actor: Actor,
        entity: PermissionTemplateEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Applies a permission template, identified by the specified unique identifier, to the current entity,
     * copying its permissions onto the entity immediately.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the permission template to be applied.
     * @return An instance of [GradewayResult], containing either a [PermissionService.ApplyTemplateError] indicating
     *         the error that occurred during the operation, or a [Boolean] indicating whether the template
     *         was applied successfully.
     */
    fun applyTemplate(actor: Actor, id: UUID): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies the specified permission template entity to the current entity, copying its permissions
     * onto the entity immediately.
     *
     * @param actor The actor performing the operation.
     * @param entity The [PermissionTemplateEntity] instance representing the template to be applied.
     * @return A [GradewayResult] containing either a [PermissionService.ApplyTemplateError] in case of a failure,
     *         or a [Boolean] indicating whether the template was applied successfully.
     */
    fun applyTemplate(
        actor: Actor,
        entity: PermissionTemplateEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Revokes a permission template, identified by the specified unique identifier, from the current entity,
     * undoing a previous [applyTemplate] operation.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the permission template to be revoked.
     * @return An instance of [GradewayResult], containing either a [PermissionService.RevokeTemplateError] indicating
     *         the error that occurred during the operation, or a [Boolean] indicating whether the template
     *         was revoked successfully.
     */
    fun revokeTemplate(actor: Actor, id: UUID): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes the specified permission template entity from the current entity, undoing a previous
     * [applyTemplate] operation.
     *
     * @param actor The actor performing the operation.
     * @param entity The [PermissionTemplateEntity] instance representing the template to be revoked.
     * @return A [GradewayResult] containing either a [PermissionService.RevokeTemplateError] in case of a failure,
     *         or a [Boolean] indicating whether the template was revoked successfully.
     */
    fun revokeTemplate(
        actor: Actor,
        entity: PermissionTemplateEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>
}
