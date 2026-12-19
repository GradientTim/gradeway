/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.reference

import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.entity.SharedAttributeEntity
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.services.shared.SharedAttributeService
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import net.kyori.adventure.key.Key

/**
 * Represents an entity or object that maintains a reference to a collection of attributes.
 *
 * This interface provides mechanisms to query and manage attributes associated with the
 * entity. Each attribute represents a specific property or characteristic, enabling
 * efficient handling of attribute data while preserving flexibility for further extension
 * or customization.
 *
 * @param TReference The type of the attribute references managed by this interface.
 */
interface AttributeReference<TReference> {
    /**
     * Represents a collection of attributes associated with the entity. Each attribute defines
     * a specific property or characteristic of the entity and can be queried or manipulated
     * to manage the entity's state effectively. This collection supports lazy queries and provides
     * efficient handling of attribute data.
     */
    val attributes: Query<TReference>

    /**
     * Adds a new attribute to the collection of attributes.
     *
     * This method attempts to add the specified attribute to the collection. If the
     * operation is successful, it returns a success result. If it fails, an error
     * describing the issue is returned.
     *
     * @param actor The actor performing the operation.
     * @param attribute The attribute to be added. It contains the type, key, and value
     *                  necessary to represent the attribute being added.
     * @return A [GradewayResult] instance which:
     *         - Contains an [SharedAttributeService.AddAttributeError] if the operation fails,
     *           detailing reasons such as the entity not being found, the attribute
     *           already existing, or an unexpected error.
     *         - Contains [Unit] upon successful addition of the attribute.
     */
    fun <TValue : Any> addAttribute(
        actor: Actor,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, SharedAttributeService.AddAttributeError>

    /**
     * Updates the value of an attribute associated with the specified key.
     *
     * This function attempts to update an attribute identified by the given key
     * to the provided value. If the operation succeeds, it returns a success result.
     * If it fails, an error detailing the reason for the failure is returned.
     *
     * @param actor The actor performing the operation.
     * @param key The unique identifier for the attribute to be updated.
     * @param value The new value to associate with the specified attribute key.
     * @return A [GradewayResult] instance which:
     *         - Contains a [SharedAttributeService.UpdateAttributeError] if the operation fails, detailing reasons
     *           such as the entity not being found, the attribute not existing, the type not being registered,
     *           or an unexpected error.
     *         - Contains [Unit] upon successful update of the attribute.
     */
    fun <TValue : Any> updateAttribute(
        actor: Actor,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, SharedAttributeService.UpdateAttributeError>

    /**
     * Removes the attribute associated with the specified key.
     *
     * This function attempts to remove an attribute identified by the given key from the collection of attributes.
     * If the operation succeeds, it returns a success result. If it fails, it provides an error detailing the reason
     * for the failure, such as the entity not being found, the attribute not existing, or an unexpected error.
     *
     * @param actor The actor performing the operation.
     * @param key The unique identifier of the attribute to be removed.
     * @return A [GradewayResult] instance which:
     *         - Contains a [SharedAttributeService.RemoveAttributeError] if the operation fails, providing details
     *           about the failure.
     *         - Contains [Unit] upon successful removal of the attribute.
     */
    fun removeAttribute(actor: Actor, key: Key): GradewayResult<Unit, SharedAttributeService.RemoveAttributeError>

    /**
     * Clears all attributes associated with the current instance.
     *
     * This method removes all attributes currently managed by the instance.
     * It returns a result indicating the success or failure of the operation.
     * The operation may fail if there are no attributes to clear, the entity
     * associated with the attributes is not found, or due to an unexpected error.
     *
     * @param actor The actor performing the operation.
     * @return A [GradewayResult] instance which:
     *         - Contains a [SharedAttributeService.ClearAttributesError] if the operation fails, detailing
     *           reasons such as no attributes found, the entity not being found, or an unexpected error.
     *         - Contains [Unit] on successful removal of all attributes.
     */
    fun clearAttributes(actor: Actor): GradewayResult<Unit, SharedAttributeService.ClearAttributesError>

    /**
     * Checks if an attribute with the specified key exists in the collection of attributes.
     *
     * This method queries the internal collection of attributes to determine whether an
     * attribute associated with the given key is present. It provides a way to verify
     * the existence of an attribute without retrieving its value or reference.
     *
     * @param key The unique identifier of the attribute to check for existence.
     * @return `true` if an attribute with the specified key exists, otherwise `false`.
     */
    fun hasAttribute(key: Key): Boolean

    /**
     * Retrieves the reference to the attribute associated with the specified key.
     *
     * This method looks up an attribute using the provided key, allowing access to its
     * associated reference. If the attribute does not exist or is not found, it returns null.
     *
     * @param key The unique key identifying the attribute to retrieve.
     * @return The reference to the attribute of type [TReference] if found, or null otherwise.
     */
    fun getAttribute(key: Key): TReference?
}
