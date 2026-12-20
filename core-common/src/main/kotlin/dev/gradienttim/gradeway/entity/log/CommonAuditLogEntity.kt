/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.log

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.database.models.log.AuditLogRow
import dev.gradienttim.gradeway.entity.CommonEntity
import java.time.Instant
import java.util.*

class CommonAuditLogEntity(
  gradeway: CommonGradeway<*>,
  row: AuditLogRow,
) : CommonEntity<AuditLogRow>(gradeway, row), AuditLogEntity {
  override val id: UUID
    get() = row.id.value

  override val actorType: String
    get() = row.actorType

  override val actorIdentifier: String?
    get() = row.actorIdentifier

  override val targetType: String
    get() = row.targetType

  override val targetId: UUID
    get() = row.targetId

  override val targetSecondaryId: UUID?
    get() = row.targetSecondaryId

  override val timestamp: Instant
    get() = row.timestamp

  override val action: String
    get() = row.action

  override val before: String?
    get() = row.before

  override val after: String?
    get() = row.after
}

fun AuditLogRow.toApi(gradeway: CommonGradeway<*>): CommonAuditLogEntity =
  CommonAuditLogEntity(gradeway, this)
