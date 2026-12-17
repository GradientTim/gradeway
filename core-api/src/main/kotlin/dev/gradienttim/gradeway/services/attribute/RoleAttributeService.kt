/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.attribute

import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.SharedAttributeEntity
import dev.gradienttim.gradeway.entity.role.RoleAttributeEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.services.AttributeService
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import net.kyori.adventure.key.Key
import java.util.*

/**
 * Service interface for managing attributes associated with roles.
 * Provides functionality to add, update, remove, and query attributes tied to roles,
 * identified either by their unique ID or their entity representation.
 */
interface RoleAttributeService {
    /**
     * Adds an attribute to a role identified by its unique ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the role to which the attribute will be added.
     * @param attribute The attribute to be added to the role.
     * @return Either an error encapsulated in [AttributeService.AddAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> addRoleAttribute(
        actor: Actor,
        id: UUID,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError>

    /**
     * Adds an attribute to a specific role entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The [RoleEntity] instance representing the role to which the attribute will be added.
     * @param attribute The attribute to be associated with the specified role entity.
     * @return A [GradewayResult] containing [AttributeService.AddAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> addRoleAttribute(
        actor: Actor,
        entity: RoleEntity,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError>

    /**
     * Adds an attribute to a role identified by its unique ID or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the role to which the attribute will be added.
     * @param attribute The attribute to be added to the role.
     * @return Either an error encapsulated in [AttributeService.AddAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> addRoleAttribute(
        actor: Actor,
        idOrName: String,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError>

    /**
     * Updates the value of an existing attribute for a role identified by its unique ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the role for which the attribute value will be updated.
     * @param key The key identifying the attribute to be updated.
     * @param value The new value to assign to the specified attribute.
     * @return A [GradewayResult] instance containing [AttributeService.UpdateAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> updateRoleAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError>

    /**
     * Updates the value of an existing attribute for a specific role entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The [RoleEntity] instance representing the role whose attribute needs to be updated.
     * @param key The [Key] identifying the attribute to be updated.
     * @param value The new value of type [TValue] to assign to the specified attribute.
     * @return A [GradewayResult] containing [AttributeService.UpdateAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> updateRoleAttribute(
        actor: Actor,
        entity: RoleEntity,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError>

    /**
     * Updates the value of an existing attribute for a role identified by its unique ID or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the role for which the attribute value will be updated.
     * @param key The key identifying the attribute to be updated.
     * @param value The new value to assign to the specified attribute.
     * @return A [GradewayResult] instance containing [AttributeService.UpdateAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> updateRoleAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError>

    /**
     * Removes an attribute associated with a role identified by its unique ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the role from which the attribute will be removed.
     * @param key The key identifying the attribute to be removed.
     * @return A [GradewayResult] containing [AttributeService.RemoveAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun removeRoleAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError>

    /**
     * Removes an attribute associated with a specific role entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The [RoleEntity] instance representing the role from which the attribute will be removed.
     * @param key The [Key] identifying the attribute to be removed.
     * @return A [GradewayResult] containing [AttributeService.RemoveAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun removeRoleAttribute(
        actor: Actor,
        entity: RoleEntity,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError>

    /**
     * Removes an attribute associated with a role identified by its unique ID or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the role from which the attribute will be removed.
     * @param key The key identifying the attribute to be removed.
     * @return A [GradewayResult] containing [AttributeService.RemoveAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun removeRoleAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError>

    /**
     * Removes all attributes associated with a role identified by its unique ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the role whose attributes should be cleared.
     * @return A [GradewayResult] containing [AttributeService.ClearAttributesError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun clearRoleAttributes(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError>

    /**
     * Removes all attributes associated with a specific role entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The [RoleEntity] instance representing the role whose attributes should be cleared.
     * @return A [GradewayResult] containing [AttributeService.ClearAttributesError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun clearRoleAttributes(
        actor: Actor,
        entity: RoleEntity,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError>

    /**
     * Removes all attributes associated with a role identified by its unique ID or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the role whose attributes should be cleared.
     * @return A [GradewayResult] containing [AttributeService.ClearAttributesError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun clearRoleAttributes(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError>

    /**
     * Determines if a role, identified by its unique ID, has an attribute associated with the specified key.
     *
     * @param id The unique identifier of the role to check for the presence of the attribute.
     * @param key The key representing the attribute to check for.
     * @return True if the attribute exists for the specified role and key, false otherwise.
     */
    fun hasRoleAttribute(id: UUID, key: Key): Boolean

    /**
     * Checks whether a specified role entity has an attribute associated with the given key.
     *
     * @param entity The RoleEntity instance representing the role to check for the attribute.
     * @param key The key representing the attribute to check for presence.
     * @return True if the specified attribute exists for the given role entity, false otherwise.
     */
    fun hasRoleAttribute(entity: RoleEntity, key: Key): Boolean

    /**
     * Determines if a role, identified by its unique ID or name, has an attribute associated with the specified key.
     *
     * @param idOrName The unique identifier or name of the role to check for the presence of the attribute.
     * @param key The key representing the attribute to check for.
     * @return True if the attribute exists for the specified role and key, false otherwise.
     */
    fun hasRoleAttribute(idOrName: String, key: Key): Boolean

    /**
     * Retrieves the role attribute associated with the given identifier and key.
     *
     * @param id The unique identifier of the role.
     * @param key The key used to identify the specific attribute of the role.
     * @return The role attribute entity if found, or null if no matching entity exists.
     */
    fun getRoleAttribute(id: UUID, key: Key): RoleAttributeEntity?

    /**
     * Retrieves a role attribute associated with the specified key from the given role entity.
     *
     * @param entity The RoleEntity from which the role attribute is to be retrieved.
     * @param key The Key representing the attribute to be retrieved from the role.
     * @return The RoleAttributeEntity corresponding to the specified key, or null if no such attribute exists.
     */
    fun getRoleAttribute(entity: RoleEntity, key: Key): RoleAttributeEntity?

    /**
     * Retrieves a role attribute entity based on the specified identifier and key.
     *
     * @param idOrName The identifier or name used to locate the role attribute.
     * @param key The key associated with the desired role attribute.
     * @return The matching RoleAttributeEntity if found, or null if no match is found.
     */
    fun getRoleAttribute(idOrName: String, key: Key): RoleAttributeEntity?

    /**
     * Resolves the attribute that effectively applies to a role identified by its unique ID.
     *
     * Sources are checked in order and the first one that defines [key] wins:
     * 1. The role's own attributes.
     * 2. Its parents, level by level, each level highest effective weight first.
     *
     * @param id The unique identifier of the role.
     * @param key The key identifying the attribute to resolve.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or the winning [RoleAttributeEntity], or `null` if no source defines it.
     */
    fun getEffectiveRoleAttribute(
        id: UUID,
        key: Key,
    ): GradewayResult<RoleAttributeEntity?, AttributeService.ResolveAttributeError>

    /**
     * Resolves the attribute that effectively applies to the given role entity.
     * See [getEffectiveRoleAttribute] for the resolution order.
     *
     * @param entity The role entity.
     * @param key The key identifying the attribute to resolve.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or the winning [RoleAttributeEntity], or `null` if no source defines it.
     */
    fun getEffectiveRoleAttribute(
        entity: RoleEntity,
        key: Key,
    ): GradewayResult<RoleAttributeEntity?, AttributeService.ResolveAttributeError>

    /**
     * Resolves the attribute that effectively applies to a role identified by its unique ID or name.
     * See [getEffectiveRoleAttribute] for the resolution order.
     *
     * @param idOrName The unique identifier or name of the role.
     * @param key The key identifying the attribute to resolve.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or the winning [RoleAttributeEntity], or `null` if no source defines it.
     */
    fun getEffectiveRoleAttribute(
        idOrName: String,
        key: Key,
    ): GradewayResult<RoleAttributeEntity?, AttributeService.ResolveAttributeError>

    /**
     * Resolves every attribute that effectively applies to a role identified by its unique ID.
     * For each key, the winning source is chosen as described in [getEffectiveRoleAttribute].
     *
     * @param id The unique identifier of the role.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or a map of each attribute key to its winning [RoleAttributeEntity].
     */
    fun getEffectiveRoleAttributes(
        id: UUID,
    ): GradewayResult<Map<Key, RoleAttributeEntity>, AttributeService.ResolveAttributeError>

    /**
     * Resolves every attribute that effectively applies to the given role entity.
     * For each key, the winning source is chosen as described in [getEffectiveRoleAttribute].
     *
     * @param entity The role entity.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or a map of each attribute key to its winning [RoleAttributeEntity].
     */
    fun getEffectiveRoleAttributes(
        entity: RoleEntity,
    ): GradewayResult<Map<Key, RoleAttributeEntity>, AttributeService.ResolveAttributeError>

    /**
     * Resolves every attribute that effectively applies to a role identified by its unique ID or name.
     * For each key, the winning source is chosen as described in [getEffectiveRoleAttribute].
     *
     * @param idOrName The unique identifier or name of the role.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or a map of each attribute key to its winning [RoleAttributeEntity].
     */
    fun getEffectiveRoleAttributes(
        idOrName: String,
    ): GradewayResult<Map<Key, RoleAttributeEntity>, AttributeService.ResolveAttributeError>
}
