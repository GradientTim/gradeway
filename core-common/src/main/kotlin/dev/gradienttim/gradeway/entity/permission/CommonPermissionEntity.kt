/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.permission

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.permission.PermissionRow
import dev.gradienttim.gradeway.entity.CommonEntity
import java.util.*
import kotlinx.serialization.json.JsonObject

class CommonPermissionEntity(
  gradeway: CommonGradeway<*>,
  row: PermissionRow,
) : CommonEntity<PermissionRow>(gradeway, row), PermissionEntity {
  override val target: Target
    get() = Target.permission(id)

  override val id: UUID
    get() = row.id.value

  override val value: String
    get() = row.value

  override val type: PermissionEntity.Type
    get() = row.type

  override val regex: Regex
    get() = row.regex

  override fun snapshot(): JsonObject = PermissionRow.serialize(row)
}

fun PermissionRow.toApi(gradeway: CommonGradeway<*>): CommonPermissionEntity =
  CommonPermissionEntity(gradeway, this)
