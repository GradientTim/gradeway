/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.github.benmanes.caffeine.cache.LoadingCache
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.database.models.player.PlayerAttributeRow
import dev.gradienttim.gradeway.database.models.player.PlayersTable
import dev.gradienttim.gradeway.entity.SharedAttributeEntity
import dev.gradienttim.gradeway.entity.player.PlayerAttributeEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.toApi
import dev.gradienttim.gradeway.messaging.payloads.MessagingAction
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.messaging.payloads.PlayerAttributeChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.PlayerAttributesClearedPayload
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.playerAttributeQuery
import dev.gradienttim.gradeway.services.attribute.PlayerAttributeService
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import java.util.*

class CommonPlayerAttributeService(
    gradeway: CommonGradeway<*>,
) : CommonAttributeService<PlayerEntity, PlayerAttributeEntity, SharedAttributeEntity>(gradeway),
    PlayerAttributeService {
    override val effectiveAttributes: LoadingCache<UUID, Map<Key, SharedAttributeEntity>>
        get() = gradeway.caches.playerEffectiveAttributes

    override fun query(): Query<PlayerAttributeEntity> = gradeway.playerAttributeQuery()

    override fun findEntity(id: UUID): PlayerEntity? = gradeway.players.findById(id)

    override fun findEntity(idOrName: String): PlayerEntity? = gradeway.players.findByIdOrName(idOrName)

    override fun idOf(entity: PlayerEntity): UUID = entity.id

    override fun <TValue : Any> createRow(
        entity: PlayerEntity,
        attribute: Attribute<TValue>,
    ): PlayerAttributeEntity = PlayerAttributeRow.new {
        this.playerId = EntityID(entity.id, PlayersTable)
        this.type = attribute.type.type
        this.key = attribute.key
        this.value = attribute.type.serialize(attribute.value)
    }.toApi(gradeway)

    override fun changedPayload(entity: PlayerEntity, key: Key, action: MessagingAction): MessagingPayload =
        PlayerAttributeChangedPayload(entity.id.toString(), key.asString(), action)

    override fun clearedPayload(entity: PlayerEntity): MessagingPayload =
        PlayerAttributesClearedPayload(entity.id.toString())
}
