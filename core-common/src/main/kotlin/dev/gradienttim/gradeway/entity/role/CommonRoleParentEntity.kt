/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.role

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.role.RoleParentRow
import dev.gradienttim.gradeway.entity.CommonEntity
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonRoleParentEntity(
  gradeway: CommonGradeway<*>,
  row: RoleParentRow,
) : CommonEntity<RoleParentRow>(gradeway, row), RoleParentEntity {
  override val target: Target
    get() = Target.roleParent(childId, parentId)

  override val parentId: UUID
    get() = row.parentId.value

  override val childId: UUID
    get() = row.childId.value

  override val parent: RoleEntity
    get() = load { parent.toApi(gradeway) }

  override val child: RoleEntity
    get() = load { child.toApi(gradeway) }

  override fun snapshot(): JsonObject = RoleParentRow.serialize(row)
}

fun RoleParentRow.toApi(gradeway: CommonGradeway<*>): CommonRoleParentEntity =
  CommonRoleParentEntity(gradeway, this)
