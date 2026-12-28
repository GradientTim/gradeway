/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import com.github.benmanes.caffeine.cache.LoadingCache
import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.AuditRecorder
import dev.gradienttim.gradeway.audit.audited
import dev.gradienttim.gradeway.database.models.permission.PermissionsTable
import dev.gradienttim.gradeway.database.models.player.PlayerPermissionRow
import dev.gradienttim.gradeway.database.models.player.PlayerPermissionsTable
import dev.gradienttim.gradeway.database.models.player.PlayersTable
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.player.CommonPlayerPermissionEntity
import dev.gradienttim.gradeway.entity.player.PlayerEntity
import dev.gradienttim.gradeway.entity.player.PlayerPermissionEntity
import dev.gradienttim.gradeway.entity.player.toApi
import dev.gradienttim.gradeway.events.player.PlayerPermissionExpiredEvent
import dev.gradienttim.gradeway.extensions.eqId
import dev.gradienttim.gradeway.messaging.payloads.MessagingPayload
import dev.gradienttim.gradeway.messaging.payloads.PlayerPermissionChangedPayload
import dev.gradienttim.gradeway.messaging.payloads.PlayerPermissionsClearedPayload
import dev.gradienttim.gradeway.permission.EffectivePermissions
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.playerPermissionQuery
import dev.gradienttim.gradeway.services.permission.PlayerPermissionService
import dev.gradienttim.gradeway.services.permission.PlayerPermissionService.RemoveExpiredPermissionsError
import dev.gradienttim.gradeway.services.shared.SharedPermissionService.SetPermissionError
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.onFailure
import dev.gradienttim.gradeway.utilities.result.resulted
import java.time.Instant
import java.util.*
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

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
    untilAt: Instant?,
  ): PlayerPermissionEntity =
    PlayerPermissionRow.new {
        this.playerId = EntityID(entity.id, PlayersTable)
        this.permissionId = EntityID(permission.id, PermissionsTable)
        this.isEnabled = enabled
        this.untilAt = untilAt
      }
      .toApi(gradeway)

  override fun updateRow(
    permissionEntity: PlayerPermissionEntity,
    enabled: Boolean,
    untilAt: Instant?,
  ) {
    super.updateRow(permissionEntity, enabled, untilAt)
    (permissionEntity as CommonPlayerPermissionEntity).row.untilAt = untilAt
  }

  override fun removeExpired(actor: Actor, entity: PlayerEntity) {
    removeExpiredPermissions(actor, entity).onFailure {
      gradeway.logger.warn("Failed to remove expired permissions of ${entity.id}: $it")
    }
  }

  override fun setPermission(
    actor: Actor,
    id: UUID,
    permission: String,
    enabled: Boolean,
    untilAt: Instant?,
  ): GradewayResult<Unit, SetPermissionError> =
    resulted<_, SetPermissionError>(SetPermissionError::Unexpected) {
      val entity = findEntity(id) ?: fail(SetPermissionError.EntityNotFound)
      setPermission(actor, entity, permission, enabled, untilAt).bind()
    }

  override fun setPermission(
    actor: Actor,
    entity: PlayerEntity,
    permission: String,
    enabled: Boolean,
    untilAt: Instant?,
  ): GradewayResult<Unit, SetPermissionError> =
    assignPermission(actor, entity, permission, enabled, untilAt)

  override fun setPermission(
    actor: Actor,
    idOrName: String,
    permission: String,
    enabled: Boolean,
    untilAt: Instant?,
  ): GradewayResult<Unit, SetPermissionError> =
    resulted<_, SetPermissionError>(SetPermissionError::Unexpected) {
      val entity = findEntity(idOrName) ?: fail(SetPermissionError.EntityNotFound)
      setPermission(actor, entity, permission, enabled, untilAt).bind()
    }

  override fun removeExpiredPermissions(
    actor: Actor,
    player: PlayerEntity,
  ): GradewayResult<List<String>, RemoveExpiredPermissionsError> =
    gradeway.audited<_, RemoveExpiredPermissionsError>(
      actor = actor,
      onException = RemoveExpiredPermissionsError::Unexpected,
    ) { audit ->
      transaction(gradeway.database) {
        deleteExpired(actor, audit, PlayerPermissionsTable.playerId eqId player.id)[player.id]
          .orEmpty()
      }
    }

  override fun removeExpiredPermissions(
    actor: Actor,
  ): GradewayResult<Map<UUID, List<String>>, RemoveExpiredPermissionsError> =
    gradeway.audited<_, RemoveExpiredPermissionsError>(
      actor = actor,
      onException = RemoveExpiredPermissionsError::Unexpected,
    ) { audit ->
      transaction(gradeway.database) { deleteExpired(actor, audit, Op.TRUE) }
    }

  private fun deleteExpired(
    actor: Actor,
    audit: AuditRecorder,
    condition: Op<Boolean>,
  ): Map<UUID, List<String>> {
    val now = gradeway.now()
    return PlayerPermissionRow.find { condition and (PlayerPermissionsTable.untilAt lessEq now) }
      .map { it.toApi(gradeway) }
      .groupBy(CommonPlayerPermissionEntity::playerId) { entity ->
        val playerId = entity.playerId
        val permission = entity.permission.value
        audit.deleted(entity)
        audit.emit(
          PlayerPermissionExpiredEvent(
            actor,
            playerId,
            permission,
            entity.isEnabled,
            entity.untilAt ?: now,
          ),
        )
        entity.row.delete()
        gradeway.messaging.publish(
          PlayerPermissionChangedPayload(playerId.toString(), permission),
        )
        permission
      }
  }

  override fun changedPayload(entity: PlayerEntity, permission: String): MessagingPayload =
    PlayerPermissionChangedPayload(entity.id.toString(), permission)

  override fun clearedPayload(entity: PlayerEntity): MessagingPayload =
    PlayerPermissionsClearedPayload(entity.id.toString())
}
