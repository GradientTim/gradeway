/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.role

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.role.RolePermissionTemplateRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.permission.toApi
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonRolePermissionTemplateEntity(
  gradeway: CommonGradeway<*>,
  row: RolePermissionTemplateRow,
) : CommonEntity<RolePermissionTemplateRow>(gradeway, row), RolePermissionTemplateEntity {
  override val target: Target
    get() = Target.rolePermissionTemplate(roleId, permissionTemplateId)

  override val roleId: UUID
    get() = row.roleId.value

  override val permissionTemplateId: UUID
    get() = row.permissionTemplateId.value

  override val role: RoleEntity
    get() = load { role.toApi(gradeway) }

  override val permissionTemplate: PermissionTemplateEntity
    get() = load { permissionTemplate.toApi(gradeway) }

  override fun snapshot(): JsonObject = RolePermissionTemplateRow.serialize(row)
}

fun RolePermissionTemplateRow.toApi(
  gradeway: CommonGradeway<*>,
): CommonRolePermissionTemplateEntity = CommonRolePermissionTemplateEntity(gradeway, this)
