/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.group

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.group.GroupPermissionRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.permission.PermissionEntity
import dev.gradienttim.gradeway.entity.permission.toApi
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonGroupPermissionEntity(
  gradeway: CommonGradeway<*>,
  row: GroupPermissionRow,
) : CommonEntity<GroupPermissionRow>(gradeway, row), GroupPermissionEntity {
  override val target: Target
    get() = Target.groupPermission(groupId, permissionId)

  override val groupId: UUID
    get() = row.groupId.value

  override val permissionId: UUID
    get() = row.permissionId.value

  override var isEnabled: Boolean by row::isEnabled

  override val group: GroupEntity
    get() = load { group.toApi(gradeway) }

  override val permission: PermissionEntity
    get() = load { permission.toApi(gradeway) }

  override fun snapshot(): JsonObject = GroupPermissionRow.serialize(row)
}

fun GroupPermissionRow.toApi(gradeway: CommonGradeway<*>): CommonGroupPermissionEntity =
  CommonGroupPermissionEntity(gradeway, this)
