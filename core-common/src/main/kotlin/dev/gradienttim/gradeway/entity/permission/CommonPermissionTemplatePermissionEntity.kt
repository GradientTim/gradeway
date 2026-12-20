/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.permission

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplatePermissionRow
import dev.gradienttim.gradeway.entity.CommonEntity
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonPermissionTemplatePermissionEntity(
  gradeway: CommonGradeway<*>,
  row: PermissionTemplatePermissionRow,
) :
  CommonEntity<PermissionTemplatePermissionRow>(gradeway, row), PermissionTemplatePermissionEntity {
  override val target: Target
    get() = Target.permissionTemplatePermission(templateId, permissionId)

  override val templateId: UUID
    get() = row.templateId.value

  override val permissionId: UUID
    get() = row.permissionId.value

  override val template: PermissionTemplateEntity
    get() = load { template.toApi(gradeway) }

  override val permission: PermissionEntity
    get() = load { permission.toApi(gradeway) }

  override fun snapshot(): JsonObject = PermissionTemplatePermissionRow.serialize(row)
}

fun PermissionTemplatePermissionRow.toApi(
  gradeway: CommonGradeway<*>,
): CommonPermissionTemplatePermissionEntity =
  CommonPermissionTemplatePermissionEntity(gradeway, this)
