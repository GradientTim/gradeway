/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.entity.role

import dev.gradienttim.gradeway.CommonGradeway
import dev.gradienttim.gradeway.attribute.Attribute
import dev.gradienttim.gradeway.audit.Target
import dev.gradienttim.gradeway.database.models.role.RoleAttributeRow
import dev.gradienttim.gradeway.entity.CommonEntity
import java.time.Instant
import java.util.*
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import net.kyori.adventure.key.Key

class CommonRoleAttributeEntity(
  gradeway: CommonGradeway<*>,
  row: RoleAttributeRow,
) : CommonEntity<RoleAttributeRow>(gradeway, row), RoleAttributeEntity {
  override val target: Target
    get() = Target.roleAttribute(id)

  override val id: UUID
    get() = row.id.value

  override val roleId: UUID
    get() = row.roleId.value

  override val type: String
    get() = row.type

  override val key: Key
    get() = row.key

  override var value: String by row::value
  override val createdAt: Instant
    get() = row.createdAt

  override val updatedAt: Instant
    get() = row.updatedAt

  override val role: RoleEntity
    get() = load { role.toApi(gradeway) }

  override val attribute: Attribute<*>
    get() = Attribute.createUnsafe(type, key, value)

  override fun snapshot(): JsonObject = buildJsonObject {
    put("id", id.toString())
    RoleAttributeRow.serialize(row).forEach { (key, value) -> put(key, value) }
  }
}

fun RoleAttributeRow.toApi(gradeway: CommonGradeway<*>): CommonRoleAttributeEntity =
  CommonRoleAttributeEntity(gradeway, this)
