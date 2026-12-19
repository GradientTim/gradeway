/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.github.benmanes.caffeine.cache.LoadingCache
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.attribute.AttributeType
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.Auditable
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.SharedAttributeEntity
import dev.gradienttim.gradeway.event.eventSubjectOf
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.attribute.*
import dev.gradienttim.gradeway.extensions.isIntegrityConstraintViolation
import dev.gradienttim.gradeway.messaging.payloads.MessagingAction
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.reference.AttributeReference
import dev.gradienttim.gradeway.registries.AttributeTypeRegistry
import dev.gradienttim.gradeway.services.shared.SharedAttributeService
import dev.gradienttim.gradeway.services.shared.SharedAttributeService.*
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.map
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.utilities.result.resulted
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.*

/**
 * The attribute logic shared by roles and players. Subclasses only say how to find the owner, how to
 * store a new attribute row, and which payloads and cache belong to their kind of owner.
 */
@Suppress("TooManyFunctions")
abstract class CommonAttributeService<TEntity, TAttributeEntity, TEffectiveEntity>(
    protected val gradeway: CommonGradeway<*>,
) : SharedAttributeService<TEntity, TAttributeEntity, TEffectiveEntity>
        where TEntity : AttributeReference<TAttributeEntity>,
              TAttributeEntity : SharedAttributeEntity,
              TAttributeEntity : Auditable,
              TEffectiveEntity : SharedAttributeEntity {
    protected abstract val effectiveAttributes: LoadingCache<UUID, Map<Key, TEffectiveEntity>>

    protected abstract fun findEntity(id: UUID): TEntity?

    protected abstract fun findEntity(idOrName: String): TEntity?

    protected abstract fun idOf(entity: TEntity): UUID

    protected abstract fun <TValue : Any> createRow(entity: TEntity, attribute: Attribute<TValue>): TAttributeEntity

    protected abstract fun changedPayload(entity: TEntity, key: Key, action: MessagingAction): MessagingPayload

    /**
     * A single payload for a whole clear instead of one [changedPayload] per removed key, since receivers
     * treat any payload as an invalidation signal and re-read the current state.
     */
    protected abstract fun clearedPayload(entity: TEntity): MessagingPayload

    override fun <TValue : Any> addAttribute(
        actor: Actor,
        id: UUID,
        attribute: Attribute<TValue>,
    ): GradewayResult<TAttributeEntity, AddAttributeError> =
        resulted<_, AddAttributeError>(AddAttributeError::Unexpected) {
            val entity = findEntity(id) ?: fail(AddAttributeError.EntityNotFound)
            addAttribute(actor, entity, attribute).bind()
        }

    override fun <TValue : Any> addAttribute(
        actor: Actor,
        idOrName: String,
        attribute: Attribute<TValue>,
    ): GradewayResult<TAttributeEntity, AddAttributeError> =
        resulted<_, AddAttributeError>(AddAttributeError::Unexpected) {
            val entity = findEntity(idOrName) ?: fail(AddAttributeError.EntityNotFound)
            addAttribute(actor, entity, attribute).bind()
        }

    override fun <TValue : Any> addAttribute(
        actor: Actor,
        entity: TEntity,
        attribute: Attribute<TValue>,
    ): GradewayResult<TAttributeEntity, AddAttributeError> =
        gradeway.audited<_, AddAttributeError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    AddAttributeError.AttributeAlreadyExists
                } else {
                    AddAttributeError.Unexpected(throwable)
                }
            },
        ) { audit ->
            if (attribute.key.asString().length > TableConstants.ATTRIBUTES_TABLE_MAX_KEY_LENGTH) {
                fail(AddAttributeError.InvalidKey)
            }
            val subject = eventSubjectOf(entity)
            fireCancellable(gradeway, AttributeAddEvent(actor, subject, attribute), AddAttributeError.Cancelled)
            transaction(gradeway.database) {
                createRow(entity, attribute).also { created ->
                    audit.created(created)
                    audit.emit(AttributeAddedEvent(actor, subject, created.key, created.type, created.value))
                }
            }
        }.onSuccess { gradeway.messaging.publish(changedPayload(entity, attribute.key, MessagingAction.CREATED)) }

    override fun <TValue : Any> updateAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
        value: TValue,
    ): GradewayResult<TAttributeEntity, UpdateAttributeError> =
        resulted<_, UpdateAttributeError>(UpdateAttributeError::Unexpected) {
            val entity = findEntity(id) ?: fail(UpdateAttributeError.EntityNotFound)
            updateAttribute(actor, entity, key, value).bind()
        }

    override fun <TValue : Any> updateAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
        value: TValue,
    ): GradewayResult<TAttributeEntity, UpdateAttributeError> =
        resulted<_, UpdateAttributeError>(UpdateAttributeError::Unexpected) {
            val entity = findEntity(idOrName) ?: fail(UpdateAttributeError.EntityNotFound)
            updateAttribute(actor, entity, key, value).bind()
        }

    override fun <TValue : Any> updateAttribute(
        actor: Actor,
        entity: TEntity,
        key: Key,
        value: TValue,
    ): GradewayResult<TAttributeEntity, UpdateAttributeError> =
        gradeway.audited<_, UpdateAttributeError>(
            actor = actor,
            onException = UpdateAttributeError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val attribute = entity.attributes.loaded().find { it.key == key }
                    ?: fail(UpdateAttributeError.AttributeNotExists)

                if (attribute !is CommonEntity<*>) {
                    val throwable = Throwable("Attribute is not a database Entity")
                    fail(UpdateAttributeError.Unexpected(throwable))
                }

                @Suppress("UNCHECKED_CAST")
                val attributeType = AttributeTypeRegistry.find(attribute.type) as? AttributeType<TValue>
                    ?: fail(UpdateAttributeError.AttributeTypeNotRegistered(attribute.type))

                val subject = eventSubjectOf(entity)
                fireCancellable(
                    gradeway,
                    AttributeUpdateEvent(actor, subject, key, value),
                    UpdateAttributeError.Cancelled,
                )

                try {
                    val before = attribute.snapshot()
                    val previousValue = attribute.value
                    var tempValue = value
                    if (attributeType.unsafe) {
                        tempValue = attributeType.deserialize(value.toString()) ?: attributeType.fallback(key)
                    }

                    attribute.value = attributeType.serialize(tempValue)
                    attribute.row.flush()
                    audit.updated(attribute, before)
                    audit.emit(AttributeUpdatedEvent(actor, subject, key, previousValue, attribute.value))

                    attribute
                } catch (throwable: Throwable) {
                    fail(UpdateAttributeError.Unexpected(throwable))
                }
            }
        }.onSuccess { gradeway.messaging.publish(changedPayload(entity, key, MessagingAction.UPDATED)) }

    override fun removeAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
    ): GradewayResult<Unit, RemoveAttributeError> =
        resulted<_, RemoveAttributeError>(RemoveAttributeError::Unexpected) {
            val entity = findEntity(id) ?: fail(RemoveAttributeError.EntityNotFound)
            removeAttribute(actor, entity, key).bind()
        }

    override fun removeAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
    ): GradewayResult<Unit, RemoveAttributeError> =
        resulted<_, RemoveAttributeError>(RemoveAttributeError::Unexpected) {
            val entity = findEntity(idOrName) ?: fail(RemoveAttributeError.EntityNotFound)
            removeAttribute(actor, entity, key).bind()
        }

    override fun removeAttribute(
        actor: Actor,
        entity: TEntity,
        key: Key,
    ): GradewayResult<Unit, RemoveAttributeError> =
        gradeway.audited<_, RemoveAttributeError>(
            actor = actor,
            onException = RemoveAttributeError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val attribute = entity.attributes.loaded().find { it.key == key }
                    ?: fail(RemoveAttributeError.AttributeNotExists)

                if (attribute !is CommonEntity<*>) {
                    val throwable = Throwable("Attribute is not a database Entity")
                    fail(RemoveAttributeError.Unexpected(throwable))
                }

                val subject = eventSubjectOf(entity)
                fireCancellable(gradeway, AttributeRemoveEvent(actor, subject, key), RemoveAttributeError.Cancelled)

                try {
                    audit.deleted(attribute)
                    audit.emit(AttributeRemovedEvent(actor, subject, key))
                    attribute.row.delete()
                } catch (throwable: Throwable) {
                    fail(RemoveAttributeError.Unexpected(throwable))
                }
            }
        }.onSuccess { gradeway.messaging.publish(changedPayload(entity, key, MessagingAction.DELETED)) }

    override fun clearAttributes(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, ClearAttributesError> =
        resulted<_, ClearAttributesError>(ClearAttributesError::Unexpected) {
            val entity = findEntity(id) ?: fail(ClearAttributesError.EntityNotFound)
            clearAttributes(actor, entity).bind()
        }

    override fun clearAttributes(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, ClearAttributesError> =
        resulted<_, ClearAttributesError>(ClearAttributesError::Unexpected) {
            val entity = findEntity(idOrName) ?: fail(ClearAttributesError.EntityNotFound)
            clearAttributes(actor, entity).bind()
        }

    override fun clearAttributes(
        actor: Actor,
        entity: TEntity,
    ): GradewayResult<Unit, ClearAttributesError> =
        gradeway.audited<_, ClearAttributesError>(
            actor = actor,
            onException = ClearAttributesError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                if (entity.attributes.loaded().isEmpty()) {
                    fail(ClearAttributesError.NoAttributesFound)
                }

                val subject = eventSubjectOf(entity)
                fireCancellable(gradeway, AttributesClearEvent(actor, subject), ClearAttributesError.Cancelled)

                try {
                    audit.emit(AttributesClearedEvent(actor, subject, entity.attributes.loaded().map { it.key }))
                    entity.attributes.loaded().forEach { attribute ->
                        if (attribute is CommonEntity<*>) {
                            audit.deleted(attribute)
                            attribute.row.delete()
                        }
                    }
                } catch (throwable: Throwable) {
                    fail(ClearAttributesError.Unexpected(throwable))
                }
            }
        }.onSuccess { gradeway.messaging.publish(clearedPayload(entity)) }

    override fun hasAttribute(id: UUID, key: Key): Boolean {
        val entity = findEntity(id) ?: return false
        return hasAttribute(entity, key)
    }

    override fun hasAttribute(entity: TEntity, key: Key): Boolean = getAttribute(entity, key) != null

    override fun hasAttribute(idOrName: String, key: Key): Boolean {
        val entity = findEntity(idOrName) ?: return false
        return hasAttribute(entity, key)
    }

    override fun getAttribute(id: UUID, key: Key): TAttributeEntity? {
        val entity = findEntity(id) ?: return null
        return getAttribute(entity, key)
    }

    override fun getAttribute(entity: TEntity, key: Key): TAttributeEntity? {
        return transaction(gradeway.database) { entity.attributes.loaded().find { it.key == key } }
    }

    override fun getAttribute(idOrName: String, key: Key): TAttributeEntity? {
        val entity = findEntity(idOrName) ?: return null
        return getAttribute(entity, key)
    }

    override fun getEffectiveAttribute(
        id: UUID,
        key: Key,
    ): GradewayResult<TEffectiveEntity?, ResolveAttributeError> = getEffectiveAttributes(id).map { it[key] }

    override fun getEffectiveAttribute(
        entity: TEntity,
        key: Key,
    ): GradewayResult<TEffectiveEntity?, ResolveAttributeError> = getEffectiveAttributes(entity).map { it[key] }

    override fun getEffectiveAttribute(
        idOrName: String,
        key: Key,
    ): GradewayResult<TEffectiveEntity?, ResolveAttributeError> = getEffectiveAttributes(idOrName).map { it[key] }

    override fun getEffectiveAttributes(
        id: UUID,
    ): GradewayResult<Map<Key, TEffectiveEntity>, ResolveAttributeError> =
        resulted<_, ResolveAttributeError>(ResolveAttributeError::Unexpected) {
            val entity = findEntity(id) ?: fail(ResolveAttributeError.EntityNotFound)
            getEffectiveAttributes(entity).bind()
        }

    override fun getEffectiveAttributes(
        entity: TEntity,
    ): GradewayResult<Map<Key, TEffectiveEntity>, ResolveAttributeError> =
        resulted<_, ResolveAttributeError>(ResolveAttributeError::Unexpected) {
            effectiveAttributes.get(idOf(entity))
        }

    override fun getEffectiveAttributes(
        idOrName: String,
    ): GradewayResult<Map<Key, TEffectiveEntity>, ResolveAttributeError> =
        resulted<_, ResolveAttributeError>(ResolveAttributeError::Unexpected) {
            val entity = findEntity(idOrName) ?: fail(ResolveAttributeError.EntityNotFound)
            getEffectiveAttributes(entity).bind()
        }
}
