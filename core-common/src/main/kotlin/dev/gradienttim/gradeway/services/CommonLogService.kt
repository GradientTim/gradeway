/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.services

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.AuditNotification
import dev.gradienttim.gradeway.audit.Snapshot
import dev.gradienttim.gradeway.database.models.log.AuditLogRow
import dev.gradienttim.gradeway.database.models.log.AuditLogsTable
import dev.gradienttim.gradeway.entity.log.AuditLogEntity
import dev.gradienttim.gradeway.entity.log.CommonAuditLogEntity
import dev.gradienttim.gradeway.entity.log.toApi
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.auditLogQuery
import dev.gradienttim.gradeway.services.log.AuditLogService
import dev.gradienttim.gradeway.utilities.result.GradewayResult
import dev.gradienttim.gradeway.utilities.result.onSuccess
import dev.gradienttim.gradeway.utilities.result.resulted
import java.time.Instant
import java.util.*
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class CommonLogService(
  val gradeway: CommonGradeway<*>,
) : LogService {
  override fun query(): Query<AuditLogEntity> = gradeway.auditLogQuery()

  override fun createAuditLog(
    actor: Actor,
    action: String,
    snapshot: Snapshot,
  ): GradewayResult<CommonAuditLogEntity, AuditLogService.CreateAuditLogError> =
    resulted<_, AuditLogService.CreateAuditLogError>(
        AuditLogService.CreateAuditLogError::Unexpected,
      ) {
        transaction(gradeway.database) {
          AuditLogRow.new {
              this.actorType = actor.type
              this.actorIdentifier = actor.identifier()
              this.targetType = snapshot.target.type
              this.targetId = snapshot.target.id
              this.targetSecondaryId = snapshot.target.secondaryId
              this.timestamp = Instant.now()
              this.action = action
              this.before = snapshot.before?.toString()
              this.after = snapshot.after?.toString()
            }
            .toApi(gradeway)
        }
      }
      .onSuccess { entry ->
        if (gradeway.configs.gradewayEntry.config.auditLog.notify) {
          gradeway.notifications.notify(
            AuditNotification(
              actor = actor,
              action = action,
              target = snapshot.target,
              before = snapshot.before,
              after = snapshot.after,
              timestamp = entry.timestamp,
            ),
          )
        }
      }

  override fun deleteAuditLog(id: UUID): GradewayResult<Unit, AuditLogService.DeleteAuditLogError> =
    resulted<_, AuditLogService.DeleteAuditLogError>(
      AuditLogService.DeleteAuditLogError::Unexpected,
    ) {
      val entity = findById(id) ?: fail(AuditLogService.DeleteAuditLogError.EntityNotFound)
      deleteAuditLog(entity).bind()
    }

  override fun deleteAuditLog(
    entity: AuditLogEntity,
  ): GradewayResult<Unit, AuditLogService.DeleteAuditLogError> =
    resulted<_, AuditLogService.DeleteAuditLogError>(
      AuditLogService.DeleteAuditLogError::Unexpected,
    ) {
      if (entity !is CommonAuditLogEntity) {
        val throwable = Throwable("Entity is not a type of CommonAuditLogEntity")
        fail(AuditLogService.DeleteAuditLogError.Unexpected(throwable))
      }
      transaction(gradeway.database) {
        entity.row.delete()
      }
    }

  override fun deleteAuditLogsBefore(
    time: Instant,
  ): GradewayResult<Int, AuditLogService.DeleteAuditLogsError> =
    resulted<_, AuditLogService.DeleteAuditLogsError>(
      AuditLogService.DeleteAuditLogsError::Unexpected,
    ) {
      transaction(gradeway.database) {
        AuditLogsTable.deleteWhere { timestamp less time }
      }
    }

  override fun findById(id: UUID): CommonAuditLogEntity? {
    return transaction(gradeway.database) {
      AuditLogRow.findById(id)?.toApi(gradeway)
    }
  }

  override fun findByActor(actor: Actor): Collection<CommonAuditLogEntity> {
    val identifier = actor.identifier()
    return transaction(gradeway.database) {
      AuditLogRow.find {
          val byType = AuditLogsTable.actorType eq actor.type
          if (identifier == null) {
            byType
          } else {
            byType and (AuditLogsTable.actorIdentifier eq identifier)
          }
        }
        .orderBy(AuditLogsTable.timestamp to SortOrder.DESC)
        .map { it.toApi(gradeway) }
    }
  }
}
