/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.role

import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplateRow
import dev.gradienttim.gradeway.database.models.permission.PermissionTemplatesTable
import dev.gradienttim.gradeway.utilities.serialize.JsonSerializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.CompositeID
import org.jetbrains.exposed.v1.core.dao.id.CompositeIdTable
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.dao.CompositeEntity
import org.jetbrains.exposed.v1.dao.CompositeEntityClass
import java.util.*

object RolePermissionTemplatesTable : CompositeIdTable(name = TableConstants.ROLE_PERMISSION_TEMPLATES_TABLE_NAME) {
    val roleId = reference(
        name = "role_id",
        refColumn = RolesTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val permissionTemplateId = reference(
        name = "permission_template_id",
        refColumn = PermissionTemplatesTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    init {
        addIdColumn(roleId)
        addIdColumn(permissionTemplateId)
        uniqueIndex(roleId, permissionTemplateId)
    }
}

class RolePermissionTemplateRow(id: EntityID<CompositeID>) : CompositeEntity(id) {
    companion object : CompositeEntityClass<RolePermissionTemplateRow>(RolePermissionTemplatesTable),
        JsonSerializable<RolePermissionTemplateRow> {
        override fun serialize(data: RolePermissionTemplateRow) = buildJsonObject {
            put("roleId", data.roleId.value.toString())
            put("permissionTemplateId", data.permissionTemplateId.value.toString())
        }

        override fun deserialize(json: JsonObject) = new {
            roleId = EntityID(
                id = UUID.fromString(json.getValue("roleId").jsonPrimitive.content),
                table = RolesTable
            )

            permissionTemplateId = EntityID(
                id = UUID.fromString(json.getValue("permissionTemplateId").jsonPrimitive.content),
                table = PermissionTemplatesTable
            )
        }
    }

    var roleId by RolePermissionTemplatesTable.roleId
    var permissionTemplateId by RolePermissionTemplatesTable.permissionTemplateId

    val role by RoleRow referencedOn RolePermissionTemplatesTable.roleId
    val permissionTemplate by PermissionTemplateRow referencedOn
            RolePermissionTemplatesTable.permissionTemplateId
}
