/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.github.benmanes.caffeine.cache.LoadingCache
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.database.models.permission.PermissionsTable
import dev.gradienttim.gradeway.database.models.player.PlayerPermissionRow
import dev.gradienttim.gradeway.database.models.player.PlayersTable
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import dev.gradienttim.gradeway.entity.player.toApi
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.messaging.payloads.PlayerPermissionChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.PlayerPermissionsClearedPayload
import dev.gradienttim.gradeway.permission.EffectivePermissions
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.playerPermissionQuery
import dev.gradienttim.gradeway.services.permission.PlayerPermissionService
import java.util.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID

class CommonPlayerPermissionService(
  gradeway: CommonGradeway<*>,
) :
  CommonEntityPermissionService<PlayerEntity, PlayerPermissionEntity>(gradeway),
  PlayerPermissionService {
  override val effectivePermissions: LoadingCache<UUID, EffectivePermissions>
    get() = gradeway.caches.playerEffectivePermissions

  override fun query(): Query<PlayerPermissionEntity> = gradeway.playerPermissionQuery()

  override fun findEntity(id: UUID): PlayerEntity? = gradeway.players.findById(id)

  override fun findEntity(idOrName: String): PlayerEntity? =
    gradeway.players.findByIdOrName(idOrName)

  override fun idOf(entity: PlayerEntity): UUID = entity.id

  override fun createRow(
    entity: PlayerEntity,
    permission: PermissionEntity,
    enabled: Boolean,
  ): PlayerPermissionEntity =
    PlayerPermissionRow.new {
        this.playerId = EntityID(entity.id, PlayersTable)
        this.permissionId = EntityID(permission.id, PermissionsTable)
        this.isEnabled = enabled
      }
      .toApi(gradeway)

  override fun changedPayload(entity: PlayerEntity, permission: String): MessagingPayload =
    PlayerPermissionChangedPayload(entity.id.toString(), permission)

  override fun clearedPayload(entity: PlayerEntity): MessagingPayload =
    PlayerPermissionsClearedPayload(entity.id.toString())
}
