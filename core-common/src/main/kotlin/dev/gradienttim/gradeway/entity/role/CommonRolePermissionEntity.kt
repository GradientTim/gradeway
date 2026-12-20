/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.role

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.role.RolePermissionRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.toApi
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonRolePermissionEntity(
  gradeway: CommonGradeway<*>,
  row: RolePermissionRow,
) : CommonEntity<RolePermissionRow>(gradeway, row), RolePermissionEntity {
  override val target: Target
    get() = Target.rolePermission(roleId, permissionId)

  override val roleId: UUID
    get() = row.roleId.value

  override val permissionId: UUID
    get() = row.permissionId.value

  override var isEnabled: Boolean by row::isEnabled

  override val role: RoleEntity
    get() = load { role.toApi(gradeway) }

  override val permission: PermissionEntity
    get() = load { permission.toApi(gradeway) }

  override fun snapshot(): JsonObject = RolePermissionRow.serialize(row)
}

fun RolePermissionRow.toApi(gradeway: CommonGradeway<*>): CommonRolePermissionEntity =
  CommonRolePermissionEntity(gradeway, this)
