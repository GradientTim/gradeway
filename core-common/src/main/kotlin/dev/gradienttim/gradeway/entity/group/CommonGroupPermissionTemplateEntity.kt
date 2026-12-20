/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.group

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.group.GroupPermissionTemplateRow
import dev.gradienttim.gradeway.entity.CommonEntity
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.entity.permission.toApi
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonGroupPermissionTemplateEntity(
  gradeway: CommonGradeway<*>,
  row: GroupPermissionTemplateRow,
) : CommonEntity<GroupPermissionTemplateRow>(gradeway, row), GroupPermissionTemplateEntity {
  override val target: Target
    get() = Target.groupPermissionTemplate(groupId, permissionTemplateId)

  override val groupId: UUID
    get() = row.groupId.value

  override val permissionTemplateId: UUID
    get() = row.permissionTemplateId.value

  override val group: GroupEntity
    get() = load { group.toApi(gradeway) }

  override val permissionTemplate: PermissionTemplateEntity
    get() = load { permissionTemplate.toApi(gradeway) }

  override fun snapshot(): JsonObject = GroupPermissionTemplateRow.serialize(row)
}

fun GroupPermissionTemplateRow.toApi(
  gradeway: CommonGradeway<*>,
): CommonGroupPermissionTemplateEntity = CommonGroupPermissionTemplateEntity(gradeway, this)
