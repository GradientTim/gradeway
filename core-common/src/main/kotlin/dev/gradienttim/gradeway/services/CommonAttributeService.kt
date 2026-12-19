/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.attribute.AttributeType
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.Auditable
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.player.PlayerAttributeRow
import dev.gradienttim.gradeway.database.models.player.PlayersTable
import dev.gradienttim.gradeway.database.models.role.RoleAttributeRow
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.SharedAttributeEntity
import dev.gradienttim.gradeway.entity.player.PlayerAttributeEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.toApi
import dev.gradienttim.gradeway.entity.role.RoleAttributeEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.toApi
import dev.gradienttim.gradeway.event.eventSubjectOf
import dev.gradienttim.gradeway.event.fireCancellable
import dev.gradienttim.gradeway.events.attribute.*
import dev.gradienttim.gradeway.extensions.isIntegrityConstraintViolation
import dev.gradienttim.gradeway.messaging.payloads.*
import dev.gradienttim.gradeway.query.loaded
import dev.gradienttim.gradeway.reference.AttributeReference
import dev.gradienttim.gradeway.registries.AttributeTypeRegistry
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.map
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.utilities.result.resulted
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.util.*

class CommonAttributeService(
    val gradeway: CommonGradeway<*>
) : AttributeService {
    init {
        gradeway.messaging.subscribe { payload -> invalidateFor(payload) }
    }

    override fun <TValue : Any> addRoleAttribute(
        actor: Actor,
        id: UUID,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError> =
        resulted<_, AttributeService.AddAttributeError>(AttributeService.AddAttributeError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(AttributeService.AddAttributeError.EntityNotFound)
            addRoleAttribute(actor, entity, attribute).bind()
        }

    override fun <TValue : Any> addRoleAttribute(
        actor: Actor,
        entity: RoleEntity,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError> = addEntityAttribute(
        actor,
        entity,
        attribute,
    ) {
        RoleAttributeRow.new {
            this.roleId = EntityID(entity.id, RolesTable)
            this.type = attribute.type.type
            this.key = attribute.key
            this.value = attribute.type.serialize(attribute.value)
        }.toApi(gradeway)
    }

    override fun <TValue : Any> addRoleAttribute(
        actor: Actor,
        idOrName: String,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError> =
        resulted<_, AttributeService.AddAttributeError>(AttributeService.AddAttributeError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(AttributeService.AddAttributeError.EntityNotFound)
            addRoleAttribute(actor, entity, attribute).bind()
        }

    override fun <TValue : Any> updateRoleAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError> =
        resulted<_, AttributeService.UpdateAttributeError>(AttributeService.UpdateAttributeError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(AttributeService.UpdateAttributeError.EntityNotFound)
            updateRoleAttribute(actor, entity, key, value).bind()
        }

    override fun <TValue : Any> updateRoleAttribute(
        actor: Actor,
        entity: RoleEntity,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError> =
        updateEntityAttribute(actor, entity, key, value)

    override fun <TValue : Any> updateRoleAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError> =
        resulted<_, AttributeService.UpdateAttributeError>(AttributeService.UpdateAttributeError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(AttributeService.UpdateAttributeError.EntityNotFound)
            updateRoleAttribute(actor, entity, key, value).bind()
        }

    override fun removeRoleAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError> =
        resulted<_, AttributeService.RemoveAttributeError>(AttributeService.RemoveAttributeError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(AttributeService.RemoveAttributeError.EntityNotFound)
            removeRoleAttribute(actor, entity, key).bind()
        }

    override fun removeRoleAttribute(
        actor: Actor,
        entity: RoleEntity,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError> = removeEntityAttribute(actor, entity, key)

    override fun removeRoleAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError> =
        resulted<_, AttributeService.RemoveAttributeError>(AttributeService.RemoveAttributeError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(AttributeService.RemoveAttributeError.EntityNotFound)
            removeRoleAttribute(actor, entity, key).bind()
        }

    override fun clearRoleAttributes(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError> =
        resulted<_, AttributeService.ClearAttributesError>(AttributeService.ClearAttributesError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(AttributeService.ClearAttributesError.EntityNotFound)
            clearRoleAttributes(actor, entity).bind()
        }

    override fun clearRoleAttributes(
        actor: Actor,
        entity: RoleEntity,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError> = clearEntityAttributes(actor, entity)

    override fun clearRoleAttributes(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError> =
        resulted<_, AttributeService.ClearAttributesError>(AttributeService.ClearAttributesError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(AttributeService.ClearAttributesError.EntityNotFound)
            clearRoleAttributes(actor, entity).bind()
        }

    override fun hasRoleAttribute(id: UUID, key: Key): Boolean {
        val entity = gradeway.roles.findById(id) ?: return false
        return hasRoleAttribute(entity, key)
    }

    override fun hasRoleAttribute(entity: RoleEntity, key: Key): Boolean {
        return transaction(gradeway.database) { entity.attributes.loaded().any { it.key == key } }
    }

    override fun hasRoleAttribute(idOrName: String, key: Key): Boolean {
        val entity = gradeway.roles.findByIdOrName(idOrName) ?: return false
        return hasRoleAttribute(entity, key)
    }

    override fun getRoleAttribute(id: UUID, key: Key): RoleAttributeEntity? {
        val entity = gradeway.roles.findById(id) ?: return null
        return getRoleAttribute(entity, key)
    }

    override fun getRoleAttribute(entity: RoleEntity, key: Key): RoleAttributeEntity? {
        return transaction(gradeway.database) { entity.attributes.loaded().find { it.key == key } }
    }

    override fun getRoleAttribute(idOrName: String, key: Key): RoleAttributeEntity? {
        val entity = gradeway.roles.findByIdOrName(idOrName) ?: return null
        return getRoleAttribute(entity, key)
    }

    override fun <TValue : Any> addPlayerAttribute(
        actor: Actor,
        id: UUID,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError> =
        resulted<_, AttributeService.AddAttributeError>(AttributeService.AddAttributeError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(AttributeService.AddAttributeError.EntityNotFound)
            addPlayerAttribute(actor, entity, attribute).bind()
        }

    override fun <TValue : Any> addPlayerAttribute(
        actor: Actor,
        entity: PlayerEntity,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError> = addEntityAttribute(
        actor,
        entity,
        attribute,
    ) {
        PlayerAttributeRow.new {
            this.playerId = EntityID(entity.id, PlayersTable)
            this.type = attribute.type.type
            this.key = attribute.key
            this.value = attribute.type.serialize(attribute.value)
        }.toApi(gradeway)
    }

    override fun <TValue : Any> addPlayerAttribute(
        actor: Actor,
        idOrName: String,
        attribute: Attribute<TValue>,
    ): GradewayResult<SharedAttributeEntity, AttributeService.AddAttributeError> =
        resulted<_, AttributeService.AddAttributeError>(AttributeService.AddAttributeError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(AttributeService.AddAttributeError.EntityNotFound)
            addPlayerAttribute(actor, entity, attribute).bind()
        }

    override fun <TValue : Any> updatePlayerAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError> =
        resulted<_, AttributeService.UpdateAttributeError>(AttributeService.UpdateAttributeError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(AttributeService.UpdateAttributeError.EntityNotFound)
            updatePlayerAttribute(actor, entity, key, value).bind()
        }

    override fun <TValue : Any> updatePlayerAttribute(
        actor: Actor,
        entity: PlayerEntity,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError> =
        updateEntityAttribute(actor, entity, key, value)

    override fun <TValue : Any> updatePlayerAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError> =
        resulted<_, AttributeService.UpdateAttributeError>(AttributeService.UpdateAttributeError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(AttributeService.UpdateAttributeError.EntityNotFound)
            updatePlayerAttribute(actor, entity, key, value).bind()
        }

    override fun removePlayerAttribute(
        actor: Actor,
        id: UUID,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError> =
        resulted<_, AttributeService.RemoveAttributeError>(AttributeService.RemoveAttributeError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(AttributeService.RemoveAttributeError.EntityNotFound)
            removePlayerAttribute(actor, entity, key).bind()
        }

    override fun removePlayerAttribute(
        actor: Actor,
        entity: PlayerEntity,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError> = removeEntityAttribute(actor, entity, key)

    override fun removePlayerAttribute(
        actor: Actor,
        idOrName: String,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError> =
        resulted<_, AttributeService.RemoveAttributeError>(AttributeService.RemoveAttributeError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(AttributeService.RemoveAttributeError.EntityNotFound)
            removePlayerAttribute(actor, entity, key).bind()
        }

    override fun clearPlayerAttributes(
        actor: Actor,
        id: UUID,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError> =
        resulted<_, AttributeService.ClearAttributesError>(AttributeService.ClearAttributesError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(AttributeService.ClearAttributesError.EntityNotFound)
            clearPlayerAttributes(actor, entity).bind()
        }

    override fun clearPlayerAttributes(
        actor: Actor,
        entity: PlayerEntity,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError> = clearEntityAttributes(actor, entity)

    override fun clearPlayerAttributes(
        actor: Actor,
        idOrName: String,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError> =
        resulted<_, AttributeService.ClearAttributesError>(AttributeService.ClearAttributesError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(AttributeService.ClearAttributesError.EntityNotFound)
            clearPlayerAttributes(actor, entity).bind()
        }

    override fun hasPlayerAttribute(id: UUID, key: Key): Boolean {
        val entity = gradeway.players.findById(id) ?: return false
        return hasPlayerAttribute(entity, key)
    }

    override fun hasPlayerAttribute(entity: PlayerEntity, key: Key): Boolean {
        return transaction(gradeway.database) { entity.attributes.loaded().any { it.key == key } }
    }

    override fun hasPlayerAttribute(idOrName: String, key: Key): Boolean {
        val entity = gradeway.players.findByIdOrName(idOrName) ?: return false
        return hasPlayerAttribute(entity, key)
    }

    override fun getPlayerAttribute(id: UUID, key: Key): PlayerAttributeEntity? {
        val entity = gradeway.players.findById(id) ?: return null
        return getPlayerAttribute(entity, key)
    }

    override fun getPlayerAttribute(entity: PlayerEntity, key: Key): PlayerAttributeEntity? {
        return transaction(gradeway.database) { entity.attributes.loaded().find { it.key == key } }
    }

    override fun getPlayerAttribute(idOrName: String, key: Key): PlayerAttributeEntity? {
        val entity = gradeway.players.findByIdOrName(idOrName) ?: return null
        return getPlayerAttribute(entity, key)
    }

    override fun getEffectiveRoleAttribute(
        id: UUID,
        key: Key,
    ): GradewayResult<RoleAttributeEntity?, AttributeService.ResolveAttributeError> =
        resulted<_, AttributeService.ResolveAttributeError>(AttributeService.ResolveAttributeError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(AttributeService.ResolveAttributeError.EntityNotFound)
            getEffectiveRoleAttribute(entity, key).bind()
        }

    override fun getEffectiveRoleAttribute(
        entity: RoleEntity,
        key: Key,
    ): GradewayResult<RoleAttributeEntity?, AttributeService.ResolveAttributeError> =
        getEffectiveRoleAttributes(entity).map { it[key] }

    override fun getEffectiveRoleAttribute(
        idOrName: String,
        key: Key,
    ): GradewayResult<RoleAttributeEntity?, AttributeService.ResolveAttributeError> =
        resulted<_, AttributeService.ResolveAttributeError>(AttributeService.ResolveAttributeError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(AttributeService.ResolveAttributeError.EntityNotFound)
            getEffectiveRoleAttribute(entity, key).bind()
        }

    override fun getEffectiveRoleAttributes(
        id: UUID,
    ): GradewayResult<Map<Key, RoleAttributeEntity>, AttributeService.ResolveAttributeError> =
        resulted<_, AttributeService.ResolveAttributeError>(AttributeService.ResolveAttributeError::Unexpected) {
            val entity = gradeway.roles.findById(id) ?: fail(AttributeService.ResolveAttributeError.EntityNotFound)
            getEffectiveRoleAttributes(entity).bind()
        }

    override fun getEffectiveRoleAttributes(
        entity: RoleEntity,
    ): GradewayResult<Map<Key, RoleAttributeEntity>, AttributeService.ResolveAttributeError> =
        resolveCached { gradeway.caches.roleEffectiveAttributes.get(entity.id) }

    override fun getEffectiveRoleAttributes(
        idOrName: String,
    ): GradewayResult<Map<Key, RoleAttributeEntity>, AttributeService.ResolveAttributeError> =
        resulted<_, AttributeService.ResolveAttributeError>(AttributeService.ResolveAttributeError::Unexpected) {
            val entity = gradeway.roles.findByIdOrName(idOrName)
                ?: fail(AttributeService.ResolveAttributeError.EntityNotFound)
            getEffectiveRoleAttributes(entity).bind()
        }

    override fun getEffectivePlayerAttribute(
        id: UUID,
        key: Key,
    ): GradewayResult<SharedAttributeEntity?, AttributeService.ResolveAttributeError> =
        resulted<_, AttributeService.ResolveAttributeError>(AttributeService.ResolveAttributeError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(AttributeService.ResolveAttributeError.EntityNotFound)
            getEffectivePlayerAttribute(entity, key).bind()
        }

    override fun getEffectivePlayerAttribute(
        entity: PlayerEntity,
        key: Key,
    ): GradewayResult<SharedAttributeEntity?, AttributeService.ResolveAttributeError> =
        getEffectivePlayerAttributes(entity).map { it[key] }

    override fun getEffectivePlayerAttribute(
        idOrName: String,
        key: Key,
    ): GradewayResult<SharedAttributeEntity?, AttributeService.ResolveAttributeError> =
        resulted<_, AttributeService.ResolveAttributeError>(AttributeService.ResolveAttributeError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(AttributeService.ResolveAttributeError.EntityNotFound)
            getEffectivePlayerAttribute(entity, key).bind()
        }

    override fun getEffectivePlayerAttributes(
        id: UUID,
    ): GradewayResult<Map<Key, SharedAttributeEntity>, AttributeService.ResolveAttributeError> =
        resulted<_, AttributeService.ResolveAttributeError>(AttributeService.ResolveAttributeError::Unexpected) {
            val entity = gradeway.players.findById(id) ?: fail(AttributeService.ResolveAttributeError.EntityNotFound)
            getEffectivePlayerAttributes(entity).bind()
        }

    override fun getEffectivePlayerAttributes(
        entity: PlayerEntity,
    ): GradewayResult<Map<Key, SharedAttributeEntity>, AttributeService.ResolveAttributeError> =
        resolveCached { gradeway.caches.playerEffectiveAttributes.get(entity.id) }

    override fun getEffectivePlayerAttributes(
        idOrName: String,
    ): GradewayResult<Map<Key, SharedAttributeEntity>, AttributeService.ResolveAttributeError> =
        resulted<_, AttributeService.ResolveAttributeError>(AttributeService.ResolveAttributeError::Unexpected) {
            val entity = gradeway.players.findByIdOrName(idOrName)
                ?: fail(AttributeService.ResolveAttributeError.EntityNotFound)
            getEffectivePlayerAttributes(entity).bind()
        }

    private fun <TResult> resolveCached(
        load: () -> TResult,
    ): GradewayResult<TResult, AttributeService.ResolveAttributeError> =
        resulted<_, AttributeService.ResolveAttributeError>(AttributeService.ResolveAttributeError::Unexpected) {
            load()
        }

    /**
     * Reacts to a [MessagingPayload] (whether it originated locally or on another server) by
     * invalidating the effective-attribute caches it affects. Player-specific payloads only evict
     * that player; anything that can change role precedence or role attributes (role attributes,
     * parents, weights, and group membership feeding effective weights) clears both caches in full,
     * mirroring the effective-permission invalidation in [CommonPermissionService].
     */
    private fun invalidateFor(payload: MessagingPayload) {
        when (payload) {
            is PlayerChangedPayload -> invalidatePlayer(payload.playerId)
            is PlayerRoleChangedPayload -> invalidatePlayer(payload.playerId)
            is PlayerAttributeChangedPayload -> invalidatePlayer(payload.playerId)
            is PlayerAttributesClearedPayload -> invalidatePlayer(payload.playerId)

            is RoleChangedPayload,
            is RoleParentChangedPayload,
            is RoleAttributeChangedPayload,
            is RoleAttributesClearedPayload,
            is GroupChangedPayload,
            is GroupRoleChangedPayload,
            is CacheFlushPayload -> gradeway.caches.invalidateEntityEffectiveAttributes()

            is PlayerPermissionChangedPayload,
            is PlayerPermissionsClearedPayload,
            is RolePermissionChangedPayload,
            is RolePermissionsClearedPayload,
            is GroupPermissionChangedPayload,
            is GroupPermissionsClearedPayload,
            is PermissionChangedPayload,
            is PermissionValueChangedPayload,
            is PermissionTypeChangedPayload,
            is PermissionTemplateChangedPayload,
            is PermissionTemplatePermissionChangedPayload,
            is PermissionTemplatePermissionsClearedPayload,
            is PermissionTemplateRoleLinkChangedPayload,
            is PermissionTemplateGroupLinkChangedPayload,
            is PermissionTemplatePlayerLinkChangedPayload,
            is TrackChangedPayload,
            is TrackStageChangedPayload,
            is EventPayload -> Unit
        }
    }

    private fun invalidatePlayer(playerId: String) {
        val uuid = runCatching { UUID.fromString(playerId) }.getOrNull() ?: return
        gradeway.caches.playerEffectiveAttributes.invalidate(uuid)
    }

    /**
     * Publishes the [MessagingPayload] matching the concrete kind of [entity] (role or player)
     * for a single attribute change. Shared by every add/update/remove/clear code path below,
     * since they all ultimately operate on an [AttributeReference] without otherwise knowing
     * which concrete entity kind they were called for.
     */
    private fun publishAttributeChanged(
        entity: AttributeReference<out SharedAttributeEntity>,
        key: Key,
        action: MessagingAction
    ) {
        val payload: MessagingPayload = when (entity) {
            is RoleEntity -> RoleAttributeChangedPayload(entity.id.toString(), key.asString(), action)
            is PlayerEntity -> PlayerAttributeChangedPayload(entity.id.toString(), key.asString(), action)
            else -> return
        }
        gradeway.messaging.publish(payload)
    }

    /**
     * Publishes a single general "all attributes cleared" [MessagingPayload] for [entity],
     * matching its concrete kind (role or player). Used by [clearEntityAttributes] instead of
     * publishing one [publishAttributeChanged] per removed key, since receivers treat any
     * payload as an invalidation signal and re-read current state rather than apply the
     * payload's fields directly (see [MessagingPayload]).
     */
    private fun publishAttributesCleared(entity: AttributeReference<out SharedAttributeEntity>) {
        val payload: MessagingPayload = when (entity) {
            is RoleEntity -> RoleAttributesClearedPayload(entity.id.toString())
            is PlayerEntity -> PlayerAttributesClearedPayload(entity.id.toString())
            else -> return
        }
        gradeway.messaging.publish(payload)
    }

    private fun <TValue : Any, TAttributeEntity : Auditable> addEntityAttribute(
        actor: Actor,
        entity: AttributeReference<out SharedAttributeEntity>,
        attribute: Attribute<TValue>,
        createEntityAttribute: () -> TAttributeEntity,
    ): GradewayResult<TAttributeEntity, AttributeService.AddAttributeError> =
        gradeway.audited<_, AttributeService.AddAttributeError>(
            actor = actor,
            onException = { throwable ->
                if (throwable.isIntegrityConstraintViolation()) {
                    AttributeService.AddAttributeError.AttributeAlreadyExists
                } else {
                    AttributeService.AddAttributeError.Unexpected(throwable)
                }
            },
        ) { audit ->
            if (attribute.key.asString().length > TableConstants.ATTRIBUTES_TABLE_MAX_KEY_LENGTH) {
                fail(AttributeService.AddAttributeError.InvalidKey)
            }
            val subject = eventSubjectOf(entity)
            fireCancellable(
                gradeway,
                AttributeAddEvent(actor, subject, attribute),
                AttributeService.AddAttributeError.Cancelled,
            )
            transaction(gradeway.database) {
                createEntityAttribute().also { created ->
                    audit.created(created)
                    if (created is SharedAttributeEntity) {
                        audit.emit(AttributeAddedEvent(actor, subject, created.key, created.type, created.value))
                    }
                }
            }
        }.onSuccess { publishAttributeChanged(entity, attribute.key, MessagingAction.CREATED) }

    private fun <TValue : Any> updateEntityAttribute(
        actor: Actor,
        entity: AttributeReference<out SharedAttributeEntity>,
        key: Key,
        value: TValue,
    ): GradewayResult<SharedAttributeEntity, AttributeService.UpdateAttributeError> =
        gradeway.audited<_, AttributeService.UpdateAttributeError>(
            actor = actor,
            onException = AttributeService.UpdateAttributeError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val attribute = entity.attributes.loaded().find { it.key == key }
                if (attribute == null) {
                    fail(AttributeService.UpdateAttributeError.AttributeNotExists)
                }

                if (attribute !is CommonEntity<*>) {
                    val throwable = Throwable("Attribute is not a database Entity")
                    fail(AttributeService.UpdateAttributeError.Unexpected(throwable))
                }

                @Suppress("UNCHECKED_CAST")
                val attributeType = AttributeTypeRegistry.find(attribute.type) as? AttributeType<TValue>
                    ?: fail(AttributeService.UpdateAttributeError.AttributeTypeNotRegistered(attribute.type))

                val subject = eventSubjectOf(entity)
                fireCancellable(
                    gradeway,
                    AttributeUpdateEvent(actor, subject, key, value),
                    AttributeService.UpdateAttributeError.Cancelled,
                )

                try {
                    val before = (attribute as? Auditable)?.snapshot()
                    val previousValue = attribute.value
                    var tempValue = value
                    if (attributeType.unsafe) {
                        tempValue = attributeType.deserialize(value.toString()) ?: attributeType.fallback(key)
                    }

                    attribute.value = attributeType.serialize(tempValue)
                    attribute.row.flush()
                    if (attribute is Auditable && before != null) {
                        audit.updated(attribute, before)
                    }
                    audit.emit(AttributeUpdatedEvent(actor, subject, key, previousValue, attribute.value))

                    attribute
                } catch (throwable: Throwable) {
                    fail(AttributeService.UpdateAttributeError.Unexpected(throwable))
                }
            }
        }.onSuccess { publishAttributeChanged(entity, key, MessagingAction.UPDATED) }

    private fun removeEntityAttribute(
        actor: Actor,
        entity: AttributeReference<out SharedAttributeEntity>,
        key: Key,
    ): GradewayResult<Unit, AttributeService.RemoveAttributeError> =
        gradeway.audited<_, AttributeService.RemoveAttributeError>(
            actor = actor,
            onException = AttributeService.RemoveAttributeError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                val attribute = entity.attributes.loaded().find { it.key == key }
                if (attribute == null) {
                    fail(AttributeService.RemoveAttributeError.AttributeNotExists)
                }

                if (attribute !is CommonEntity<*>) {
                    val throwable = Throwable("Attribute is not a database Entity")
                    fail(AttributeService.RemoveAttributeError.Unexpected(throwable))
                }

                val subject = eventSubjectOf(entity)
                fireCancellable(
                    gradeway,
                    AttributeRemoveEvent(actor, subject, key),
                    AttributeService.RemoveAttributeError.Cancelled,
                )

                try {
                    (attribute as? Auditable)?.let { audit.deleted(it) }
                    audit.emit(AttributeRemovedEvent(actor, subject, key))
                    attribute.row.delete()
                } catch (throwable: Throwable) {
                    fail(AttributeService.RemoveAttributeError.Unexpected(throwable))
                }
            }
        }.onSuccess { publishAttributeChanged(entity, key, MessagingAction.DELETED) }

    private fun clearEntityAttributes(
        actor: Actor,
        entity: AttributeReference<out SharedAttributeEntity>,
    ): GradewayResult<Unit, AttributeService.ClearAttributesError> =
        gradeway.audited<_, AttributeService.ClearAttributesError>(
            actor = actor,
            onException = AttributeService.ClearAttributesError::Unexpected,
        ) { audit ->
            transaction(gradeway.database) {
                if (entity.attributes.loaded().isEmpty()) {
                    fail(AttributeService.ClearAttributesError.NoAttributesFound)
                }

                val subject = eventSubjectOf(entity)
                fireCancellable(
                    gradeway,
                    AttributesClearEvent(actor, subject),
                    AttributeService.ClearAttributesError.Cancelled,
                )

                try {
                    audit.emit(AttributesClearedEvent(actor, subject, entity.attributes.loaded().map { it.key }))
                    entity.attributes.loaded().forEach { attributeEntity ->
                        if (attributeEntity is CommonEntity<*>) {
                            (attributeEntity as? Auditable)?.let { audit.deleted(it) }
                            attributeEntity.row.delete()
                        }
                    }
                } catch (throwable: Throwable) {
                    fail(AttributeService.ClearAttributesError.Unexpected(throwable))
                }
            }
        }.onSuccess { publishAttributesCleared(entity) }
}
