/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.attribute

import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.SharedAttributeEntity
import dev.gradienttim.gradeway.entity.player.PlayerAttributeEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.services.AttributeService
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import net.kyori.adventure.key.Key
import java.util.*

/**
 * Service interface for managing player attributes.
 * Provides methods to add, update, remove, clear, and query player attributes using either
 * player IDs or player entities.
 */
interface PlayerAttributeService {
    /**
     * Adds a new attribute to a player identified by their unique ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player.
     * @param attribute The attribute to be added to the player.
     * @return A [GradewayResult] containing [AttributeService.AddAttributeError] in case of a failure, or [Unit] on success.
     */
    fun <TValue : Any> addPlayerAttribute(
        actor: Actor,
        id: UUID,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError>

    /**
     * Adds a new attribute to the given player entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The player entity to which the attribute will be added.
     * @param attribute The attribute to be added to the player.
     * @return A [GradewayResult] containing [AttributeService.AddAttributeError] if the operation fails, or [Unit] if successful.
     */
    fun <TValue : Any> addPlayerAttribute(
        actor: Actor,
        entity: PlayerEntity,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError>

    /**
     * Adds a new attribute to a player identified by their unique ID or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player.
     * @param attribute The attribute to be added to the player.
     * @return A [GradewayResult] containing [AttributeService.AddAttributeError] in case of a failure, or [Unit] on success.
     */
    fun <TValue : Any> addPlayerAttribute(
        actor: Actor,
        idOrName: String,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError>

    /**
     * Updates the attribute of a player identified by their unique ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player whose attribute is being updated.
     * @param key The key identifying the attribute to be updated.
     * @param value The new value to set for the specified attribute.
     * @return A [GradewayResult] containing [AttributeService.UpdateAttributeError] in case of an error, or [Unit] if the operation succeeds.
     */
    fun <TValue : Any> updatePlayerAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError>

    /**
     * Updates the specified attribute of a player entity with a new value.
     *
     * @param actor The actor performing the operation.
     * @param entity The player entity whose attribute is being updated.
     * @param key The key that identifies the attribute to be updated.
     * @param value The new value to set for the specified attribute.
     * @return A [GradewayResult] containing [AttributeService.UpdateAttributeError] if the operation fails,
     *         or [Unit] if the update is successful.
     */
    fun <TValue : Any> updatePlayerAttribute(
        actor: Actor,
        entity: PlayerEntity,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError>

    /**
     * Updates the attribute of a player identified by their unique ID or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player whose attribute is being updated.
     * @param key The key identifying the attribute to be updated.
     * @param value The new value to set for the specified attribute.
     * @return A [GradewayResult] containing [AttributeService.UpdateAttributeError] in case of an error, or [Unit] if the operation succeeds.
     */
    fun <TValue : Any> updatePlayerAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError>

    /**
     * Removes a specific attribute from a player identified by their unique ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player whose attribute is to be removed.
     * @param key The key that identifies the attribute to be removed.
     * @return A [GradewayResult] containing [AttributeService.RemoveAttributeError] in case of a failure,
     *         or [Unit] if the attribute is successfully removed.
     */
    fun removePlayerAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError>

    /**
     * Removes a specific attribute from the specified player entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The player entity from which the attribute is to be removed.
     * @param key The key that identifies the attribute to be removed.
     * @return A [GradewayResult] containing [AttributeService.RemoveAttributeError] if the operation fails,
     *         or [Unit] if the attribute is successfully removed.
     */
    fun removePlayerAttribute(
        actor: Actor,
        entity: PlayerEntity,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError>

    /**
     * Removes a specific attribute from a player identified by their unique ID or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player whose attribute is to be removed.
     * @param key The key that identifies the attribute to be removed.
     * @return A [GradewayResult] containing [AttributeService.RemoveAttributeError] in case of a failure,
     *         or [Unit] if the attribute is successfully removed.
     */
    fun removePlayerAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError>

    /**
     * Clears all attributes associated with the player identified by their unique ID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the player whose attributes are to be cleared.
     * @return A [GradewayResult] containing [AttributeService.ClearAttributesError] if the operation fails,
     *         or [Unit] if the attributes are successfully cleared.
     */
    fun clearPlayerAttributes(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError>

    /**
     * Clears all attributes associated with the given player entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The player entity whose attributes are to be cleared.
     * @return A [GradewayResult] containing [AttributeService.ClearAttributesError] if the operation fails,
     *         or [Unit] if the attributes are successfully cleared.
     */
    fun clearPlayerAttributes(
        actor: Actor,
        entity: PlayerEntity,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError>

    /**
     * Clears all attributes associated with the player identified by their unique ID or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the player whose attributes are to be cleared.
     * @return A [GradewayResult] containing [AttributeService.ClearAttributesError] if the operation fails,
     *         or [Unit] if the attributes are successfully cleared.
     */
    fun clearPlayerAttributes(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError>

    /**
     * Checks if a player identified by their unique ID has a specific attribute.
     *
     * @param id The unique identifier of the player.
     * @param key The key identifying the attribute to check.
     * @return `true` if the player has the specified attribute, otherwise `false`.
     */
    fun hasPlayerAttribute(id: UUID, key: Key): Boolean

    /**
     * Checks if the given player entity has a specific attribute.
     *
     * @param entity The player entity to check for the attribute.
     * @param key The key identifying the attribute to check.
     * @return `true` if the player entity has the specified attribute, otherwise `false`.
     */
    fun hasPlayerAttribute(entity: PlayerEntity, key: Key): Boolean

    /**
     * Checks if a player identified by their unique ID or name has a specific attribute.
     *
     * @param idOrName The unique identifier or name of the player.
     * @param key The key identifying the attribute to check.
     * @return `true` if the player has the specified attribute, otherwise `false`.
     */
    fun hasPlayerAttribute(idOrName: String, key: Key): Boolean

    /**
     * Retrieves a specific attribute of a player identified by their unique ID.
     *
     * @param id The unique identifier of the player whose attribute is being retrieved.
     * @param key The key identifying the attribute to retrieve.
     * @return The [PlayerAttributeEntity] containing the attribute if found, or `null` if the attribute does not exist.
     */
    fun getPlayerAttribute(id: UUID, key: Key): PlayerAttributeEntity?

    /**
     * Retrieves the attribute of a player based on the provided key.
     *
     * @param entity The player entity whose attribute is to be retrieved.
     * @param key The key representing the specific attribute to retrieve.
     * @return The player attribute entity if found, otherwise null.
     */
    fun getPlayerAttribute(entity: PlayerEntity, key: Key): PlayerAttributeEntity?

    /**
     * Retrieves the attribute of a player based on the provided identifier and key.
     *
     * @param idOrName The unique identifier or name of the player whose attribute is to be retrieved.
     * @param key The key associated with the specific attribute to be fetched.
     * @return The player's attribute matching the given key, or null if no attribute is found.
     */
    fun getPlayerAttribute(idOrName: String, key: Key): PlayerAttributeEntity?

    /**
     * Resolves the attribute that effectively applies to a player identified by their unique ID.
     *
     * Sources are checked in order and the first one that defines [key] wins:
     * 1. The player's own attributes.
     * 2. The player's active (not paused, not expired) roles, highest effective weight first.
     * 3. The parents of those roles, level by level, each level highest effective weight first.
     *
     * @param id The unique identifier of the player.
     * @param key The key identifying the attribute to resolve.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or the winning attribute ([PlayerAttributeEntity] or a role's attribute), or `null` if no source defines it.
     */
    fun getEffectivePlayerAttribute(
        id: UUID,
        key: Key,
    ): GradewayResult<SharedAttributeEntity?, AttributeService.ResolveAttributeError>

    /**
     * Resolves the attribute that effectively applies to the given player entity.
     * See [getEffectivePlayerAttribute] for the resolution order.
     *
     * @param entity The player entity.
     * @param key The key identifying the attribute to resolve.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or the winning attribute, or `null` if no source defines it.
     */
    fun getEffectivePlayerAttribute(
        entity: PlayerEntity,
        key: Key,
    ): GradewayResult<SharedAttributeEntity?, AttributeService.ResolveAttributeError>

    /**
     * Resolves the attribute that effectively applies to a player identified by their unique ID or name.
     * See [getEffectivePlayerAttribute] for the resolution order.
     *
     * @param idOrName The unique identifier or name of the player.
     * @param key The key identifying the attribute to resolve.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or the winning attribute, or `null` if no source defines it.
     */
    fun getEffectivePlayerAttribute(
        idOrName: String,
        key: Key,
    ): GradewayResult<SharedAttributeEntity?, AttributeService.ResolveAttributeError>

    /**
     * Resolves every attribute that effectively applies to a player identified by their unique ID.
     * For each key, the winning source is chosen as described in [getEffectivePlayerAttribute].
     *
     * @param id The unique identifier of the player.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or a map of each attribute key to its winning attribute.
     */
    fun getEffectivePlayerAttributes(
        id: UUID,
    ): GradewayResult<Map<Key, SharedAttributeEntity>, AttributeService.ResolveAttributeError>

    /**
     * Resolves every attribute that effectively applies to the given player entity.
     * For each key, the winning source is chosen as described in [getEffectivePlayerAttribute].
     *
     * @param entity The player entity.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or a map of each attribute key to its winning attribute.
     */
    fun getEffectivePlayerAttributes(
        entity: PlayerEntity,
    ): GradewayResult<Map<Key, SharedAttributeEntity>, AttributeService.ResolveAttributeError>

    /**
     * Resolves every attribute that effectively applies to a player identified by their unique ID or name.
     * For each key, the winning source is chosen as described in [getEffectivePlayerAttribute].
     *
     * @param idOrName The unique identifier or name of the player.
     * @return A [GradewayResult] containing [AttributeService.ResolveAttributeError] if the operation fails,
     *         or a map of each attribute key to its winning attribute.
     */
    fun getEffectivePlayerAttributes(
        idOrName: String,
    ): GradewayResult<Map<Key, SharedAttributeEntity>, AttributeService.ResolveAttributeError>
}
