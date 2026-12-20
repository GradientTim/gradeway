/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.permission

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Actor
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplatePermissionsTable
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplateRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.extensions.eqId
import dev.gradienttim.gradeway.query.Query
import dev.gradienttim.gradeway.query.permissionTemplatePermissionQuery
import java.time.Instant
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonPermissionTemplateEntity(
  gradeway: CommonGradeway<*>,
  row: PermissionTemplateRow,
) : CommonEntity<PermissionTemplateRow>(gradeway, row), PermissionTemplateEntity {
  override val target: Target
    get() = Target.permissionTemplate(id)

  override val id: UUID
    get() = row.id.value

  override val name: String
    get() = row.name

  override val assignedTo: PermissionTemplateEntity.AssignedTo
    get() = row.assignedTo

  override val createdAt: Instant
    get() = row.createdAt

  override val updatedAt: Instant
    get() = row.updatedAt

  override val permissions: Query<PermissionTemplatePermissionEntity>
    get() =
      gradeway.permissionTemplatePermissionQuery(
        PermissionTemplatePermissionsTable.templateId eqId id,
      )

  override fun snapshot(): JsonObject = PermissionTemplateRow.serialize(row)

  override fun setName(actor: Actor, name: String) =
    gradeway.templates.setTemplateName(actor, this, name)

  override fun setAssignedTo(actor: Actor, assignedTo: PermissionTemplateEntity.AssignedTo) =
    gradeway.templates.setTemplateAssignedTo(actor, this, assignedTo)
}

fun PermissionTemplateRow.toApi(gradeway: CommonGradeway<*>): CommonPermissionTemplateEntity =
  CommonPermissionTemplateEntity(gradeway, this)
