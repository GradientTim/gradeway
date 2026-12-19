/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.role

import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.permission.PermissionRow
import dev.gradienttim.gradeway.database.models.permission.PermissionsTable
import dev.gradienttim.gradeway.utilities.serialize.JsonSerializable
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.CompositeID
import org.jetbrains.exposed.v1.core.dao.id.CompositeIdTable
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.dao.CompositeEntity
import org.jetbrains.exposed.v1.dao.CompositeEntityClass
import java.util.*

object RolePermissionsTable : CompositeIdTable(name = TableConstants.ROLE_PERMISSIONS_TABLE_NAME) {
    val roleId = reference(
        name = "role_id",
        refColumn = RolesTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val permissionId = reference(
        name = "permission_id",
        refColumn = PermissionsTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val isEnabled = bool("is_enabled").default(true)

    init {
        addIdColumn(roleId)
        addIdColumn(permissionId)
    }
}

class RolePermissionRow(id: EntityID<CompositeID>) : CompositeEntity(id) {
    companion object : CompositeEntityClass<RolePermissionRow>(RolePermissionsTable),
        JsonSerializable<RolePermissionRow> {
        override fun serialize(data: RolePermissionRow): JsonObject = buildJsonObject {
            put("roleId", data.roleId.value.toString())
            put("permissionId", data.permissionId.value.toString())
            put("isEnabled", data.isEnabled)
        }

        override fun deserialize(json: JsonObject): RolePermissionRow = new {
            roleId = EntityID(
                id = UUID.fromString(json.getValue("roleId").jsonPrimitive.content),
                table = RolesTable
            )

            permissionId = EntityID(
                id = UUID.fromString(json.getValue("permissionId").jsonPrimitive.content),
                table = PermissionsTable
            )

            isEnabled = json.getValue("isEnabled").jsonPrimitive.boolean
        }
    }

    var roleId by RolePermissionsTable.roleId
    var permissionId by RolePermissionsTable.permissionId

    var isEnabled by RolePermissionsTable.isEnabled

    val role by RoleRow referencedOn RolePermissionsTable.roleId
    val permission by PermissionRow referencedOn RolePermissionsTable.permissionId
}
