/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.role

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.role.RoleGroupRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.group.GroupEntity
import dev.gradienttim.gradeway.entity.group.toApi
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonRoleGroupEntity(
  gradeway: CommonGradeway<*>,
  row: RoleGroupRow,
) : CommonEntity<RoleGroupRow>(gradeway, row), RoleGroupEntity {
  override val target: Target
    get() = Target.roleGroup(roleId, groupId)

  override val roleId: UUID
    get() = row.roleId.value

  override val groupId: UUID
    get() = row.groupId.value

  override val role: RoleEntity
    get() = load { role.toApi(gradeway) }

  override val group: GroupEntity
    get() = load { group.toApi(gradeway) }

  override fun snapshot(): JsonObject = RoleGroupRow.serialize(row)
}

fun RoleGroupRow.toApi(gradeway: CommonGradeway<*>): CommonRoleGroupEntity =
  CommonRoleGroupEntity(gradeway, this)
