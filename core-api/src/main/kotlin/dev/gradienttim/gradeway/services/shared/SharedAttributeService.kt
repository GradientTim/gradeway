/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services.shared

import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.SharedAttributeEntity
import dev.gradienttim.gradeway.event.EventCancelledError
import dev.gradienttim.gradeway.query.Repository
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import net.kyori.adventure.key.Key
import java.util.*

/**
 * Service interface for managing shared attributes associated with entities.
 *
 * @param TEntity The type of the entity to which the attributes belong.
 * @param TAttributeEntity The type of an attribute stored on the entity itself.
 * @param TEffectiveEntity The type of an effective attribute, which can be inherited from another kind of entity.
 */
interface SharedAttributeService<
    TEntity,
    TAttributeEntity : SharedAttributeEntity,
    TEffectiveEntity : SharedAttributeEntity,
    > : Repository<TAttributeEntity> {
    /**
     * Adds an attribute to an entity identified by the given UUID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the entity to which the attribute will be added.
     * @param attribute The attribute to be added to the entity.
     * @return Either an error of type [AddAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> addAttribute(
        actor: Actor,
        id: UUID,
        attribute: Attribute<TValue>,
    ): GradewayResult<TAttributeEntity, AddAttributeError>

    /**
     * Adds an attribute to the specified entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The entity to which the attribute will be added.
     * @param attribute The attribute to be added to the entity.
     * @return Either an error of type [AddAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> addAttribute(
        actor: Actor,
        entity: TEntity,
        attribute: Attribute<TValue>,
    ): GradewayResult<TAttributeEntity, AddAttributeError>

    /**
     * Adds an attribute to an entity identified by the given unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the entity to which the attribute will be added.
     * @param attribute The attribute to be added to the entity.
     * @return Either an error of type [AddAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> addAttribute(
        actor: Actor,
        idOrName: String,
        attribute: Attribute<TValue>,
    ): GradewayResult<TAttributeEntity, AddAttributeError>

    /**
     * Updates the value of an existing attribute for a specific entity.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the entity whose attribute should be updated.
     * @param key The key identifying the attribute to be updated.
     * @param value The new value to assign to the attribute.
     * @return Either an error of type [UpdateAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> updateAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
        value: TValue,
    ): GradewayResult<TAttributeEntity, UpdateAttributeError>

    /**
     * Updates the value of an existing attribute for the specified entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The entity whose attribute is to be updated.
     * @param key The key identifying the attribute to be updated.
     * @param value The new value to assign to the attribute.
     * @return Either an error of type [UpdateAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> updateAttribute(
        actor: Actor,
        entity: TEntity,
        key: Key,
        value: TValue,
    ): GradewayResult<TAttributeEntity, UpdateAttributeError>

    /**
     * Updates the value of an existing attribute for an entity identified by the given unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the entity whose attribute should be updated.
     * @param key The key identifying the attribute to be updated.
     * @param value The new value to assign to the attribute.
     * @return Either an error of type [UpdateAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun <TValue : Any> updateAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
        value: TValue,
    ): GradewayResult<TAttributeEntity, UpdateAttributeError>

    /**
     * Removes an attribute identified by the given key from an entity specified by its unique identifier.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the entity from which the attribute should be removed.
     * @param key The key identifying the attribute to be removed.
     * @return Either an error of type [RemoveAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun removeAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
    ): GradewayResult<Unit, RemoveAttributeError>

    /**
     * Removes an attribute identified by the given key from the specified entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The entity from which the attribute should be removed.
     * @param key The key identifying the attribute to be removed.
     * @return Either an error of type [RemoveAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun removeAttribute(
        actor: Actor,
        entity: TEntity,
        key: Key,
    ): GradewayResult<Unit, RemoveAttributeError>

    /**
     * Removes an attribute identified by the given key from an entity specified by its unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the entity from which the attribute should be removed.
     * @param key The key identifying the attribute to be removed.
     * @return Either an error of type [RemoveAttributeError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun removeAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
    ): GradewayResult<Unit, RemoveAttributeError>

    /**
     * Clears all attributes associated with the entity identified by the given UUID.
     *
     * @param actor The actor performing the operation.
     * @param id The unique identifier of the entity whose attributes are to be cleared.
     * @return Either an error of type [ClearAttributesError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun clearAttributes(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, ClearAttributesError>

    /**
     * Clears all attributes associated with the specified entity.
     *
     * @param actor The actor performing the operation.
     * @param entity The entity whose attributes are to be cleared.
     * @return Either an error of type [ClearAttributesError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun clearAttributes(
        actor: Actor,
        entity: TEntity,
    ): GradewayResult<Unit, ClearAttributesError>

    /**
     * Clears all attributes associated with the entity identified by the given unique identifier or name.
     *
     * @param actor The actor performing the operation.
     * @param idOrName The unique identifier or name of the entity whose attributes are to be cleared.
     * @return Either an error of type [ClearAttributesError] if the operation fails,
     *         or `true` if the update succeeds.
     */
    fun clearAttributes(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, ClearAttributesError>

    /**
     * Checks if an attribute with the specified key exists for the entity identified by the given UUID.
     *
     * @param id The unique identifier of the entity to check for the attribute.
     * @param key The key identifying the attribute to check.
     * @return `true` if the attribute exists for the specified entity, otherwise `false`.
     */
    fun hasAttribute(
        id: UUID,
        key: Key,
    ): Boolean

    /**
     * Checks if an attribute exists for the specified entity using the given key.
     *
     * @param entity The entity to check for the attribute.
     * @param key The key identifying the attribute to check.
     * @return `true` if the attribute exists for the provided entity and key, otherwise `false`.
     */
    fun hasAttribute(
        entity: TEntity,
        key: Key,
    ): Boolean

    /**
     * Checks if an attribute exists for the entity identified by the given unique identifier or name.
     *
     * @param idOrName The unique identifier or name of the entity to check for the attribute.
     * @param key The key identifying the attribute to check.
     * @return `true` if the attribute exists for the specified entity, otherwise `false`.
     */
    fun hasAttribute(
        idOrName: String,
        key: Key,
    ): Boolean

    /**
     * Retrieves the attribute identified by the given key for the entity specified by the unique identifier.
     *
     * @param id The unique identifier of the entity whose attribute is to be retrieved.
     * @param key The key identifying the attribute to retrieve.
     * @return The attribute associated with the given key for the specified entity, or null if the attribute is not found.
     */
    fun getAttribute(
        id: UUID,
        key: Key,
    ): TAttributeEntity?

    /**
     * Retrieves the attribute identified by the given key for the specified entity.
     *
     * @param entity The entity from which the attribute is to be retrieved.
     * @param key The key identifying the attribute to retrieve.
     * @return The attribute associated with the given key for the specified entity, or null if the attribute is not found.
     */
    fun getAttribute(
        entity: TEntity,
        key: Key,
    ): TAttributeEntity?

    /**
     * Retrieves the attribute identified by the given key for the entity specified by the unique identifier or name.
     *
     * @param idOrName The unique identifier or name of the entity whose attribute is to be retrieved.
     * @param key The key identifying the attribute to retrieve.
     * @return The attribute associated with the given key for the specified entity, or null if the attribute is not found.
     */
    fun getAttribute(
        idOrName: String,
        key: Key,
    ): TAttributeEntity?

    /**
     * Resolves the attribute that effectively applies to the entity identified by the given UUID,
     * taking inherited sources (such as roles and role parents) into account. The first source that
     * defines [key] wins.
     *
     * @param id The unique identifier of the entity.
     * @param key The key identifying the attribute to resolve.
     * @return Either an error of type [ResolveAttributeError] if the operation fails,
     *         or the winning attribute, or `null` if no source defines it.
     */
    fun getEffectiveAttribute(
        id: UUID,
        key: Key,
    ): GradewayResult<TEffectiveEntity?, ResolveAttributeError>

    /**
     * Resolves the attribute that effectively applies to the specified entity.
     * See [getEffectiveAttribute] for details.
     *
     * @param entity The entity.
     * @param key The key identifying the attribute to resolve.
     * @return Either an error of type [ResolveAttributeError] if the operation fails,
     *         or the winning attribute, or `null` if no source defines it.
     */
    fun getEffectiveAttribute(
        entity: TEntity,
        key: Key,
    ): GradewayResult<TEffectiveEntity?, ResolveAttributeError>

    /**
     * Resolves the attribute that effectively applies to the entity identified by the given unique identifier
     * or name. See [getEffectiveAttribute] for details.
     *
     * @param idOrName The unique identifier or name of the entity.
     * @param key The key identifying the attribute to resolve.
     * @return Either an error of type [ResolveAttributeError] if the operation fails,
     *         or the winning attribute, or `null` if no source defines it.
     */
    fun getEffectiveAttribute(
        idOrName: String,
        key: Key,
    ): GradewayResult<TEffectiveEntity?, ResolveAttributeError>

    /**
     * Resolves every attribute that effectively applies to the entity identified by the given UUID.
     * See [getEffectiveAttribute] for how the winning source per key is chosen.
     *
     * @param id The unique identifier of the entity.
     * @return Either an error of type [ResolveAttributeError] if the operation fails,
     *         or a map of each attribute key to its winning attribute.
     */
    fun getEffectiveAttributes(
        id: UUID,
    ): GradewayResult<Map<Key, TEffectiveEntity>, ResolveAttributeError>

    /**
     * Resolves every attribute that effectively applies to the specified entity.
     * See [getEffectiveAttribute] for how the winning source per key is chosen.
     *
     * @param entity The entity.
     * @return Either an error of type [ResolveAttributeError] if the operation fails,
     *         or a map of each attribute key to its winning attribute.
     */
    fun getEffectiveAttributes(
        entity: TEntity,
    ): GradewayResult<Map<Key, TEffectiveEntity>, ResolveAttributeError>

    /**
     * Resolves every attribute that effectively applies to the entity identified by the given unique identifier
     * or name. See [getEffectiveAttribute] for how the winning source per key is chosen.
     *
     * @param idOrName The unique identifier or name of the entity.
     * @return Either an error of type [ResolveAttributeError] if the operation fails,
     *         or a map of each attribute key to its winning attribute.
     */
    fun getEffectiveAttributes(
        idOrName: String,
    ): GradewayResult<Map<Key, TEffectiveEntity>, ResolveAttributeError>

    sealed interface AddAttributeError {
        object Cancelled : AddAttributeError, EventCancelledError
        object EntityNotFound : AddAttributeError
        object AttributeAlreadyExists : AddAttributeError
        object InvalidKey : AddAttributeError
        data class Unexpected(val throwable: Throwable) : AddAttributeError
    }

    sealed interface UpdateAttributeError {
        object Cancelled : UpdateAttributeError, EventCancelledError
        object EntityNotFound : UpdateAttributeError
        object AttributeNotExists : UpdateAttributeError
        data class AttributeTypeNotRegistered(val type: String) : UpdateAttributeError
        data class Unexpected(val throwable: Throwable) : UpdateAttributeError
    }

    sealed interface RemoveAttributeError {
        object Cancelled : RemoveAttributeError, EventCancelledError
        object EntityNotFound : RemoveAttributeError
        object AttributeNotExists : RemoveAttributeError
        data class Unexpected(val throwable: Throwable) : RemoveAttributeError
    }

    sealed interface ClearAttributesError {
        object Cancelled : ClearAttributesError, EventCancelledError
        object EntityNotFound : ClearAttributesError
        object NoAttributesFound : ClearAttributesError
        data class Unexpected(val throwable: Throwable) : ClearAttributesError
    }

    sealed interface ResolveAttributeError {
        object EntityNotFound : ResolveAttributeError
        data class Unexpected(val throwable: Throwable) : ResolveAttributeError
    }
}
