/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.permission

import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplatePermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.RolePermissionTemplateEntity
import dev.gradienttim.gradeway.services.PermissionService
import dev.gradienttim.gradeway.services.PermissionService.CreateTemplateError
import dev.gradienttim.gradeway.services.PermissionService.DeleteTemplateError
import dev.gradienttim.gradeway.spec.TemplateCreateSpec
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.jdbc.SizedIterable
import java.util.*

@Suppress("TooManyFunctions", "LargeClass")
interface TemplatePermissionService {
    /**
     * Creates a permission template with the specified name.
     *
     * @param actor The actor performing the operation.
     * @param name The name of the template to be created.
     * @param builder Configures further properties of the template before it is created.
     * @return Either a CreateTemplateError indicating why the template could not be created,
     * or a PermissionTemplateEntity representing the successfully created template.
     */
    fun createTemplate(
        actor: Actor,
        name: String,
        builder: TemplateCreateSpec.() -> Unit,
    ): GradewayResult<PermissionTemplateEntity, CreateTemplateError>

    /**
     * Creates a permission template without configuring further properties.
     *
     * @see createTemplate
     */
    fun createTemplate(
        actor: Actor,
        name: String,
    ): GradewayResult<PermissionTemplateEntity, CreateTemplateError> = createTemplate(actor, name) {}

    /**
     * Creates a permission template with the properties of [spec], which is copied and not modified.
     *
     * @see createTemplate
     */
    fun createTemplate(
        actor: Actor,
        spec: TemplateCreateSpec,
    ): GradewayResult<PermissionTemplateEntity, CreateTemplateError> = createTemplate(actor, spec.name) {
        assignedTo = spec.assignedTo
    }

    /**
     * Deletes a template identified by the given ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the template to be deleted.
     * @return Either an error of type DeleteTemplateError if the deletion fails, or the deleted PermissionTemplateEntity on success.
     */
    fun deleteTemplate(
        actor: Actor,
        id: UUID,
    ): GradewayResult<PermissionTemplateEntity, DeleteTemplateError>

    /**
     * Updates the template name associated with a given identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the template to be updated.
     * @param name The new name to set for the template.
     * @return Either an error of type PermissionService.SetNameTemplateError if the operation fails,
     *         or a Boolean indicating success if the operation is completed.
     */
    fun setTemplateName(
        actor: Actor,
        id: UUID,
        name: String,
    ): GradewayResult<Boolean, PermissionService.SetNameTemplateError>

    /**
     * Updates the template name for the given permission template entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The permission template entity whose name is to be updated.
     * @param name The new name to set for the permission template.
     * @return Either an error indicating why the update failed
     * or a boolean indicating whether the update was successful.
     */
    fun setTemplateName(
        actor: Actor,
        entity: PermissionTemplateEntity,
        name: String,
    ): GradewayResult<Boolean, PermissionService.SetNameTemplateError>

    /**
     * Sets the template name for a given identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The identifier or name of the template to update.
     * @param name The new name to be assigned to the template.
     * @return Either an error of type PermissionService.SetNameTemplateError if the operation fails,
     *         or a Boolean indicating success.
     */
    fun setTemplateName(
        actor: Actor,
        idOrName: String,
        name: String,
    ): GradewayResult<Boolean, PermissionService.SetNameTemplateError>

    /**
     * Updates the entity to assign a permission template to a specific target.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the permission template to be updated.
     * @param assignedTo The target to which the permission template should be assigned.
     * @return Either an error of type SetAssignedToTemplateError if the operation fails,
     *         or a Boolean indicating whether the assignment was successful.
     */
    fun setTemplateAssignedTo(
        actor: Actor,
        id: UUID,
        assignedTo: PermissionTemplateEntity.AssignedTo,
    ): GradewayResult<Boolean, PermissionService.SetAssignedToTemplateError>

    /**
     * Updates the assigned entity for a given permission template.
     *
     * @param actor The actor performing the operation.
     * @param entity The permission template entity to be updated.
     * @param assignedTo The entity to which the template should be assigned.
     * @return Either an error of type SetAssignedToTemplateError or a Boolean indicating success.
     */
    fun setTemplateAssignedTo(
        actor: Actor,
        entity: PermissionTemplateEntity,
        assignedTo: PermissionTemplateEntity.AssignedTo,
    ): GradewayResult<Boolean, PermissionService.SetAssignedToTemplateError>

    /**
     * Sets the assigned-to entity for a specific permission template.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the permission template.
     * @param assignedTo The entity to which the template is being assigned.
     * @return Either an error if the assignment fails, or a boolean indicating success.
     */
    fun setTemplateAssignedTo(
        actor: Actor,
        idOrName: String,
        assignedTo: PermissionTemplateEntity.AssignedTo,
    ): GradewayResult<Boolean, PermissionService.SetAssignedToTemplateError>

    /**
     * Retrieves a permission template entity based on the provided template ID.
     *
     * @param id The unique identifier of the template to be retrieved.
     * @return The permission template entity if found, or null if no template with the specified ID exists.
     */
    fun findTemplateById(id: UUID): PermissionTemplateEntity?

    /**
     * Finds and retrieves a permission template based on the provided name.
     *
     * @param name The name of the template to search for.
     * @return The matching PermissionTemplateEntity if found, or null otherwise.
     */
    fun findTemplateByName(name: String): PermissionTemplateEntity?

    /**
     * Retrieves a permission template entity based on the provided ID or name.
     *
     * This method searches for a template entity that matches the given value
     * as either an ID or a name. If no matching entity is found, it returns null.
     *
     * @param value The identifier or name of the permission template to be retrieved.
     * @return The matching [PermissionTemplateEntity] if found, or null if no match exists.
     */
    fun findTemplateByIdOrName(value: String): PermissionTemplateEntity?

    /**
     * Adds a permission to a permission template by associating the given permission ID with the specified template ID.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to which the permission will be added.
     * @param permissionId The unique identifier of the permission to be added to the template.
     * @return Either an error of type AddPermissionToTemplateError if the operation fails,
     *         or a PermissionTemplatePermissionEntity representing the association if the operation succeeds.
     */
    fun addPermissionToTemplate(
        actor: Actor,
        templateId: UUID,
        permissionId: UUID,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError>

    /**
     * Adds a specified permission to a given permission template.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to which the permission will be added.
     * @param permissionId The unique identifier of the permission to be added.
     * @return Either an error indicating why the operation failed
     * or the newly created PermissionTemplatePermissionEntity if the operation succeeds.
     */
    fun addPermissionToTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionId: UUID,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError>

    /**
     * Adds a permission to a specified permission template.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to which the permission will be added.
     * @param permission The permission entity that will be added to the specified template.
     * @return Either an error of type PermissionService.AddPermissionToTemplateError if the operation fails,
     *         or the newly created PermissionTemplatePermissionEntity if the addition is successful.
     */
    fun addPermissionToTemplate(
        actor: Actor,
        templateId: UUID,
        permission: PermissionEntity,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError>

    /**
     * Adds a permission to a specified template.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The identifier or name of the template to which the permission will be added.
     * @param permission The permission entity that needs to be added to the template.
     * @return A `GradewayResult` containing either an error of type `PermissionService.AddPermissionToTemplateError`
     *         if the operation fails, or a `PermissionTemplatePermissionEntity` if the operation succeeds.
     */
    fun addPermissionToTemplate(
        actor: Actor,
        templateIdOrName: String,
        permission: PermissionEntity,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError>

    /**
     * Adds a permission to a specified permission template.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The identifier or name of the permission template to which the permission will be added.
     * @param permissionId The unique identifier of the permission to be added to the template.
     * @return Either an error of type AddPermissionToTemplateError if the operation fails,
     *         or the updated PermissionTemplatePermissionEntity if the operation succeeds.
     */
    fun addPermissionToTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionId: UUID,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError>

    /**
     * Adds a specified permission to a given permission template.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to which the permission will be added.
     * @param permission The permission entity to be added to the template.
     * @return Either an error indicating why the operation failed
     * or the newly created PermissionTemplatePermissionEntity if the operation succeeds.
     */
    fun addPermissionToTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permission: PermissionEntity,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError>

    /**
     * Adds a permission identified by its ID or value to a specified permission template.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to which the permission will be added.
     * @param permissionIdOrValue The unique identifier or value of the permission to be added to the template.
     * @return Either an error of type AddPermissionToTemplateError if the operation fails,
     *         or the newly created PermissionTemplatePermissionEntity if the operation succeeds.
     */
    fun addPermissionToTemplate(
        actor: Actor,
        templateId: UUID,
        permissionIdOrValue: String,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError>

    /**
     * Adds a permission identified by its ID or value to a specified permission template.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to which the permission will be added.
     * @param permissionIdOrValue The unique identifier or value of the permission to be added to the template.
     * @return Either an error of type AddPermissionToTemplateError if the operation fails,
     *         or the newly created PermissionTemplatePermissionEntity if the operation succeeds.
     */
    fun addPermissionToTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionIdOrValue: String,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError>

    /**
     * Adds a permission identified by its ID or value to a permission template identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to which the permission will be added.
     * @param permissionIdOrValue The unique identifier or value of the permission to be added to the template.
     * @return Either an error of type AddPermissionToTemplateError if the operation fails,
     *         or the newly created PermissionTemplatePermissionEntity if the operation succeeds.
     */
    fun addPermissionToTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionIdOrValue: String,
    ): GradewayResult<PermissionTemplatePermissionEntity, PermissionService.AddPermissionToTemplateError>

    /**
     * Removes a permission from a permission template identified by the given IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template from which the permission will be removed.
     * @param permissionId The unique identifier of the permission to be removed.
     * @return Either an error of type RemovePermissionFromTemplateError if the operation fails,
     *         or Unit if the removal was successful.
     */
    fun removePermissionFromTemplate(
        actor: Actor,
        templateId: UUID,
        permissionId: UUID,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError>

    /**
     * Removes a permission from a specified permission template.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity from which the permission will be removed.
     * @param permissionId The unique identifier of the permission to be removed.
     * @return Either an error of type RemovePermissionFromTemplateError if the operation fails,
     *         or Unit if the removal was successful.
     */
    fun removePermissionFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionId: UUID,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError>

    /**
     * Removes a permission from a permission template identified by the given template ID.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template from which the permission will be removed.
     * @param permission The permission entity to be removed from the template.
     * @return Either an error of type RemovePermissionFromTemplateError if the operation fails,
     *         or Unit if the removal was successful.
     */
    fun removePermissionFromTemplate(
        actor: Actor,
        templateId: UUID,
        permission: PermissionEntity,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError>

    /**
     * Removes a permission from a permission template identified by the given ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The identifier or name of the permission template from which the permission will be removed.
     * @param permission The permission entity to be removed from the template.
     * @return Either an error of type RemovePermissionFromTemplateError if the operation fails,
     *         or Unit if the removal was successful.
     */
    fun removePermissionFromTemplate(
        actor: Actor,
        templateIdOrName: String,
        permission: PermissionEntity,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError>

    /**
     * Removes a permission from a permission template identified by the given ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The identifier or name of the permission template from which the permission will be removed.
     * @param permissionId The unique identifier of the permission to be removed.
     * @return Either an error of type RemovePermissionFromTemplateError if the operation fails,
     *         or Unit if the removal was successful.
     */
    fun removePermissionFromTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionId: UUID,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError>

    /**
     * Removes a permission from a specified permission template.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity from which the permission will be removed.
     * @param permission The permission entity to be removed from the template.
     * @return Either an error of type RemovePermissionFromTemplateError if the operation fails,
     *         or Unit if the removal was successful.
     */
    fun removePermissionFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permission: PermissionEntity,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError>

    /**
     * Removes a permission identified by its ID or value from a specified permission template.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template from which the permission will be removed.
     * @param permissionIdOrValue The unique identifier or value of the permission to be removed.
     * @return Either an error of type RemovePermissionFromTemplateError if the operation fails,
     *         or Unit if the removal was successful.
     */
    fun removePermissionFromTemplate(
        actor: Actor,
        templateId: UUID,
        permissionIdOrValue: String,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError>

    /**
     * Removes a permission identified by its ID or value from a specified permission template.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity from which the permission will be removed.
     * @param permissionIdOrValue The unique identifier or value of the permission to be removed.
     * @return Either an error of type RemovePermissionFromTemplateError if the operation fails,
     *         or Unit if the removal was successful.
     */
    fun removePermissionFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
        permissionIdOrValue: String,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError>

    /**
     * Removes a permission identified by its ID or value from a permission template identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template from which the permission will be removed.
     * @param permissionIdOrValue The unique identifier or value of the permission to be removed.
     * @return Either an error of type RemovePermissionFromTemplateError if the operation fails,
     *         or Unit if the removal was successful.
     */
    fun removePermissionFromTemplate(
        actor: Actor,
        templateIdOrName: String,
        permissionIdOrValue: String,
    ): GradewayResult<Unit, PermissionService.RemovePermissionFromTemplateError>

    /**
     * Clears all permissions associated with the specified permission template.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template whose permissions will be cleared.
     * @return Either an error of type ClearPermissionsFromTemplateError if the operation fails,
     *         or Unit if the permissions were cleared successfully.
     */
    fun clearPermissionsFromTemplate(
        actor: Actor,
        templateId: UUID,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsFromTemplateError>

    /**
     * Clears all permissions associated with the specified permission template entity.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity whose permissions will be cleared.
     * @return Either an error of type ClearPermissionsFromTemplateError if the operation fails,
     *         or Unit if the permissions were cleared successfully.
     */
    fun clearPermissionsFromTemplate(
        actor: Actor,
        template: PermissionTemplateEntity,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsFromTemplateError>

    /**
     * Clears all permissions associated with the permission template identified by the given ID or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The identifier or name of the permission template whose permissions will be cleared.
     * @return Either an error of type ClearPermissionsFromTemplateError if the operation fails,
     *         or Unit if the permissions were cleared successfully.
     */
    fun clearPermissionsFromTemplate(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, PermissionService.ClearPermissionsFromTemplateError>

    /**
     * Retrieves a list of permission templates, optionally filtered, ordered, and limited.
     *
     * @param where An optional lambda returning a boolean expression used to filter the results.
     * @param orderBy A set of column and sort order pairs used to order the results.
     * @param limit The maximum number of templates to return.
     * @return A SizedIterable containing the matching PermissionTemplateEntity instances.
     */
    fun listTemplates(
        where: (() -> Op<Boolean>)? = null,
        orderBy: Set<Pair<Expression<*>, SortOrder>> = emptySet(),
        limit: Int = 20
    ): SizedIterable<PermissionTemplateEntity>

    /**
     * Retrieves up to 20 permission templates, without filtering or ordering them.
     *
     * @see listTemplates
     */
    fun listTemplates(): SizedIterable<PermissionTemplateEntity> = listTemplates(null)

    /**
     * Retrieves up to [limit] permission templates, without filtering or ordering them.
     *
     * @see listTemplates
     */
    fun listTemplates(limit: Int): SizedIterable<PermissionTemplateEntity> = listTemplates(null, emptySet(), limit)

    /**
     * Links a permission template to a role identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be linked.
     * @param roleId The unique identifier of the role to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or a RolePermissionTemplateEntity representing the created link if the operation succeeds.
     */
    fun linkTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to the specified role.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be linked.
     * @param role The role entity to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or a RolePermissionTemplateEntity representing the created link if the operation succeeds.
     */
    fun linkTemplateToRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to a role identified by the given role ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be linked.
     * @param roleId The unique identifier of the role to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or a RolePermissionTemplateEntity representing the created link if the operation succeeds.
     */
    fun linkTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to the specified role.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be linked.
     * @param role The role entity to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or a RolePermissionTemplateEntity representing the created link if the operation succeeds.
     */
    fun linkTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError>

    /**
     * Links a permission template identified by its ID or name to a role identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be linked.
     * @param roleId The unique identifier of the role to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or a RolePermissionTemplateEntity representing the created link if the operation succeeds.
     */
    fun linkTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError>

    /**
     * Links a permission template identified by its ID or name to the specified role.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be linked.
     * @param role The role entity to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or a RolePermissionTemplateEntity representing the created link if the operation succeeds.
     */
    fun linkTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be linked.
     * @param roleIdOrName The unique identifier or name of the role to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or a RolePermissionTemplateEntity representing the created link if the operation succeeds.
     */
    fun linkTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError>

    /**
     * Links the specified permission template to a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be linked.
     * @param roleIdOrName The unique identifier or name of the role to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or a RolePermissionTemplateEntity representing the created link if the operation succeeds.
     */
    fun linkTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError>

    /**
     * Links a permission template identified by its ID or name to a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be linked.
     * @param roleIdOrName The unique identifier or name of the role to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or a RolePermissionTemplateEntity representing the created link if the operation succeeds.
     */
    fun linkTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<RolePermissionTemplateEntity, PermissionService.LinkTemplateError>

    /**
     * Removes the link between a permission template and a role identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be unlinked.
     * @param roleId The unique identifier of the role from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and the specified role.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be unlinked.
     * @param role The role entity from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and a role identified by the given role ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be unlinked.
     * @param roleId The unique identifier of the role from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and the specified role.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be unlinked.
     * @param role The role entity from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template identified by its ID or name and a role identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be unlinked.
     * @param roleId The unique identifier of the role from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template identified by its ID or name and the specified role.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be unlinked.
     * @param role The role entity from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be unlinked.
     * @param roleIdOrName The unique identifier or name of the role from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between the specified permission template and a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be unlinked.
     * @param roleIdOrName The unique identifier or name of the role from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template identified by its ID or name and a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be unlinked.
     * @param roleIdOrName The unique identifier or name of the role from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Applies a permission template to a role identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be applied.
     * @param roleId The unique identifier of the role to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to the specified role.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be applied.
     * @param role The role entity to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to a role identified by the given role ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be applied.
     * @param roleId The unique identifier of the role to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to the specified role.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be applied.
     * @param role The role entity to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template identified by its ID or name to a role identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be applied.
     * @param roleId The unique identifier of the role to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template identified by its ID or name to the specified role.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be applied.
     * @param role The role entity to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be applied.
     * @param roleIdOrName The unique identifier or name of the role to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies the specified permission template to a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be applied.
     * @param roleIdOrName The unique identifier or name of the role to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template identified by its ID or name to a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be applied.
     * @param roleIdOrName The unique identifier or name of the role to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Revokes a permission template from a role identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be revoked.
     * @param roleId The unique identifier of the role from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from the specified role.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be revoked.
     * @param role The role entity from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from a role identified by the given role ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be revoked.
     * @param roleId The unique identifier of the role from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from the specified role.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be revoked.
     * @param role The role entity from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template identified by its ID or name from a role identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be revoked.
     * @param roleId The unique identifier of the role from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template identified by its ID or name from the specified role.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be revoked.
     * @param role The role entity from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        role: RoleEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be revoked.
     * @param roleIdOrName The unique identifier or name of the role from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromRole(
        actor: Actor,
        templateId: UUID,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes the specified permission template from a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be revoked.
     * @param roleIdOrName The unique identifier or name of the role from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromRole(
        actor: Actor,
        template: PermissionTemplateEntity,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template identified by its ID or name from a role identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be revoked.
     * @param roleIdOrName The unique identifier or name of the role from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromRole(
        actor: Actor,
        templateIdOrName: String,
        roleIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Links a permission template to a player identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be linked.
     * @param playerId The unique identifier of the player to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to the specified player.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be linked.
     * @param player The player entity to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to a player identified by the given player ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be linked.
     * @param playerId The unique identifier of the player to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to the specified player.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be linked.
     * @param player The player entity to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template identified by its ID or name to a player identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be linked.
     * @param playerId The unique identifier of the player to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template identified by its ID or name to the specified player.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be linked.
     * @param player The player entity to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be linked.
     * @param playerIdOrName The unique identifier or name of the player to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links the specified permission template to a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be linked.
     * @param playerIdOrName The unique identifier or name of the player to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template identified by its ID or name to a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be linked.
     * @param playerIdOrName The unique identifier or name of the player to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Removes the link between a permission template and a player identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be unlinked.
     * @param playerId The unique identifier of the player from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and the specified player.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be unlinked.
     * @param player The player entity from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and a player identified by the given player ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be unlinked.
     * @param playerId The unique identifier of the player from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and the specified player.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be unlinked.
     * @param player The player entity from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template identified by its ID or name and a player identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be unlinked.
     * @param playerId The unique identifier of the player from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template identified by its ID or name and the specified player.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be unlinked.
     * @param player The player entity from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be unlinked.
     * @param playerIdOrName The unique identifier or name of the player from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between the specified permission template and a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be unlinked.
     * @param playerIdOrName The unique identifier or name of the player from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template identified by its ID or name and a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be unlinked.
     * @param playerIdOrName The unique identifier or name of the player from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Applies a permission template to a player identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be applied.
     * @param playerId The unique identifier of the player to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to the specified player.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be applied.
     * @param player The player entity to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to a player identified by the given player ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be applied.
     * @param playerId The unique identifier of the player to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a given permission template to the specified player.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template to be applied.
     * @param player The player entity to which the template will be applied.
     * @return A `GradewayResult` containing an error of type `PermissionService.ApplyTemplateError`
     * if the operation fails, or `Boolean` indicating success.
     */
    fun applyTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template identified by its ID or name to a player identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be applied.
     * @param playerId The unique identifier of the player to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template identified by its ID or name to the specified player.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be applied.
     * @param player The player entity to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be applied.
     * @param playerIdOrName The unique identifier or name of the player to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies the specified permission template to a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be applied.
     * @param playerIdOrName The unique identifier or name of the player to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template identified by its ID or name to a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be applied.
     * @param playerIdOrName The unique identifier or name of the player to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Revokes a specific template from a player identified by their unique ID.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the template to revoke.
     * @param playerId The unique identifier of the player from whom the template will be revoked.
     * @return Either a PermissionService.RevokeTemplateError indicating the error if the operation fails,
     *         or a Boolean value indicating success if the operation is completed.
     */
    fun revokeTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a specific permission template from a player.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to revoke.
     * @param player The player entity from which the permission template will be revoked.
     * @return Either a `RevokeTemplateError` indicating the reason for
     */
    fun revokeTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from a specific player.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template to be revoked.
     * @param playerId The unique identifier of the player from whom the template will be revoked.
     * @return Either an error detailing why the revocation failed or a boolean indicating success.
     */
    fun revokeTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from a specified player.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template to be revoked from the player.
     * @param player The player entity from whom the permission template is to be revoked.
     * @return Either an error describing the failure to revoke the template or a boolean indicating success.
     */
    fun revokeTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template identified by its ID or name from a player identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be revoked.
     * @param playerId The unique identifier of the player from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template identified by its ID or name from the specified player.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be revoked.
     * @param player The player entity from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        player: PlayerEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be revoked.
     * @param playerIdOrName The unique identifier or name of the player from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromPlayer(
        actor: Actor,
        templateId: UUID,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes the specified permission template from a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be revoked.
     * @param playerIdOrName The unique identifier or name of the player from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromPlayer(
        actor: Actor,
        template: PermissionTemplateEntity,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template identified by its ID or name from a player identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be revoked.
     * @param playerIdOrName The unique identifier or name of the player from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromPlayer(
        actor: Actor,
        templateIdOrName: String,
        playerIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Links a permission template to a group identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be linked.
     * @param groupId The unique identifier of the group to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to the specified group.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be linked.
     * @param group The group entity to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to a player identified by the given group ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be linked.
     * @param groupId The unique identifier of the group to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to the specified group.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be linked.
     * @param group The group entity to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template identified by its ID or name to a group identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be linked.
     * @param groupId The unique identifier of the group to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template identified by its ID or name to the specified group.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be linked.
     * @param group The group entity to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template to a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be linked.
     * @param groupIdOrName The unique identifier or name of the group to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links the specified permission template to a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be linked.
     * @param groupIdOrName The unique identifier or name of the group to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Links a permission template identified by its ID or name to a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be linked.
     * @param groupIdOrName The unique identifier or name of the group to which the template will be linked.
     * @return Either an error of type LinkTemplateError if the operation fails,
     *         or Unit if the link was created successfully.
     */
    fun linkTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.LinkTemplateError>

    /**
     * Removes the link between a permission template and a group identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be unlinked.
     * @param groupId The unique identifier of the group from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and the specified group.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be unlinked.
     * @param group The group entity from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and a player identified by the given group ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be unlinked.
     * @param groupId The unique identifier of the group from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and the specified group.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be unlinked.
     * @param group The group entity from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template identified by its ID or name and a group identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be unlinked.
     * @param groupId The unique identifier of the group from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template identified by its ID or name and the specified group.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be unlinked.
     * @param group The group entity from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template and a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be unlinked.
     * @param groupIdOrName The unique identifier or name of the group from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between the specified permission template and a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be unlinked.
     * @param groupIdOrName The unique identifier or name of the group from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Removes the link between a permission template identified by its ID or name and a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be unlinked.
     * @param groupIdOrName The unique identifier or name of the group from which the template will be unlinked.
     * @return Either an error of type UnlinkTemplateError if the operation fails,
     *         or Unit if the unlinking was successful.
     */
    fun unlinkTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Unit, PermissionService.UnlinkTemplateError>

    /**
     * Applies a permission template to a group identified by their respective IDs.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be applied.
     * @param groupId The unique identifier of the group to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to the specified group.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be applied.
     * @param group The group entity to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to a player identified by the given group ID.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be applied.
     * @param groupId The unique identifier of the group to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a given permission template to the specified group.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template to be applied.
     * @param group The group entity to which the template will be applied.
     * @return A `GradewayResult` containing an error of type `PermissionService.ApplyTemplateError`
     * if the operation fails, or `Boolean` indicating success.
     */
    fun applyTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template identified by its ID or name to a group identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be applied.
     * @param groupId The unique identifier of the group to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template identified by its ID or name to the specified group.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be applied.
     * @param group The group entity to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template to a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be applied.
     * @param groupIdOrName The unique identifier or name of the group to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies the specified permission template to a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be applied.
     * @param groupIdOrName The unique identifier or name of the group to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Applies a permission template identified by its ID or name to a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be applied.
     * @param groupIdOrName The unique identifier or name of the group to which the template will be applied.
     * @return Either an error of type ApplyTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was applied successfully.
     */
    fun applyTemplateToGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.ApplyTemplateError>

    /**
     * Revokes a specific template from a group identified by their unique ID.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the template to revoke.
     * @param groupId The unique identifier of the group from whom the template will be revoked.
     * @return Either a PermissionService.RevokeTemplateError indicating the error if the operation fails,
     *         or a Boolean value indicating success if the operation is completed.
     */
    fun revokeTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a specific permission template from a group.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to revoke.
     * @param group The group entity from which the permission template will be revoked.
     * @return Either a `RevokeTemplateError` indicating the reason for
     */
    fun revokeTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from a specific group.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template to be revoked.
     * @param groupId The unique identifier of the group from whom the template will be revoked.
     * @return Either an error detailing why the revocation failed or a boolean indicating success.
     */
    fun revokeTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from a specified group.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template to be revoked from the player.
     * @param group The group entity from whom the permission template is to be revoked.
     * @return Either an error describing the failure to revoke the template or a boolean indicating success.
     */
    fun revokeTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template identified by its ID or name from a group identified by its ID.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be revoked.
     * @param groupId The unique identifier of the group from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupId: UUID,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template identified by its ID or name from the specified group.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be revoked.
     * @param group The group entity from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        group: GroupEntity,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template from a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateId The unique identifier of the permission template to be revoked.
     * @param groupIdOrName The unique identifier or name of the group from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromGroup(
        actor: Actor,
        templateId: UUID,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes the specified permission template from a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param template The permission template entity to be revoked.
     * @param groupIdOrName The unique identifier or name of the group from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromGroup(
        actor: Actor,
        template: PermissionTemplateEntity,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>

    /**
     * Revokes a permission template identified by its ID or name from a group identified by its ID or name.
     *
     * @param actor The actor performing the operation.
     * @param templateIdOrName The unique identifier or name of the permission template to be revoked.
     * @param groupIdOrName The unique identifier or name of the group from which the template will be revoked.
     * @return Either an error of type RevokeTemplateError if the operation fails,
     *         or a Boolean indicating whether the template was revoked successfully.
     */
    fun revokeTemplateFromGroup(
        actor: Actor,
        templateIdOrName: String,
        groupIdOrName: String,
    ): GradewayResult<Boolean, PermissionService.RevokeTemplateError>
}
