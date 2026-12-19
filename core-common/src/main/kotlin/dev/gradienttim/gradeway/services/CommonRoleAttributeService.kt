/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.github.benmanes.caffeine.cache.LoadingCache
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.database.models.role.RoleAttributeRow
import dev.gradienttim.gradeway.database.models.role.RolesTable
import dev.gradienttim.gradeway.entity.role.RoleAttributeEntity
import dev.gradienttim.gradeway.entity.role.RoleEntity
import dev.gradienttim.gradeway.entity.role.toApi
import dev.gradienttim.gradeway.messaging.payloads.MessagingAction
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.messaging.payloads.RoleAttributeChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.RoleAttributesClearedPayload
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.roleAttributeQuery
import dev.gradienttim.gradeway.services.attribute.RoleAttributeService
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import java.util.*

class CommonRoleAttributeService(
    gradeway: CommonGradeway<*>,
) : CommonAttributeService<RoleEntity, RoleAttributeEntity, RoleAttributeEntity>(gradeway), RoleAttributeService {
    override val effectiveAttributes: LoadingCache<UUID, Map<Key, RoleAttributeEntity>>
        get() = gradeway.caches.roleEffectiveAttributes

    override fun query(): Query<RoleAttributeEntity> = gradeway.roleAttributeQuery()

    override fun findEntity(id: UUID): RoleEntity? = gradeway.roles.findById(id)

    override fun findEntity(idOrName: String): RoleEntity? = gradeway.roles.findByIdOrName(idOrName)

    override fun idOf(entity: RoleEntity): UUID = entity.id

    override fun <TValue : Any> createRow(
        entity: RoleEntity,
        attribute: Attribute<TValue>,
    ): RoleAttributeEntity = RoleAttributeRow.new {
        this.roleId = EntityID(entity.id, RolesTable)
        this.type = attribute.type.type
        this.key = attribute.key
        this.value = attribute.type.serialize(attribute.value)
    }.toApi(gradeway)

    override fun changedPayload(entity: RoleEntity, key: Key, action: MessagingAction): MessagingPayload =
        RoleAttributeChangedPayload(entity.id.toString(), key.asString(), action)

    override fun clearedPayload(entity: RoleEntity): MessagingPayload =
        RoleAttributesClearedPayload(entity.id.toString())
}
