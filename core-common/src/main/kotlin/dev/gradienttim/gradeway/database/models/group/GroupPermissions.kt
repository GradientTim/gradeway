/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.group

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

object GroupPermissionsTable : CompositeIdTable(name = TableConstants.GROUP_PERMISSIONS_TABLE_NAME) {
    val groupId = reference(
        name = "group_id",
        refColumn = GroupsTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val permissionId = reference(
        name = "permission_id",
        refColumn = PermissionsTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val isEnabled = bool("is_enabled").default(true)

    init {
        addIdColumn(groupId)
        addIdColumn(permissionId)
    }
}

class GroupPermissionRow(id: EntityID<CompositeID>) : CompositeEntity(id) {
    companion object : CompositeEntityClass<GroupPermissionRow>(GroupPermissionsTable),
        JsonSerializable<GroupPermissionRow> {
        override fun serialize(data: GroupPermissionRow): JsonObject = buildJsonObject {
            put("groupId", data.groupId.value.toString())
            put("permissionId", data.permissionId.value.toString())
            put("isEnabled", data.isEnabled)
        }

        override fun deserialize(json: JsonObject): GroupPermissionRow = new {
            groupId = EntityID(
                id = UUID.fromString(json.getValue("groupId").jsonPrimitive.content),
                table = GroupsTable
            )

            permissionId = EntityID(
                id = UUID.fromString(json.getValue("permissionId").jsonPrimitive.content),
                table = PermissionsTable
            )

            isEnabled = json.getValue("isEnabled").jsonPrimitive.boolean
        }
    }

    var groupId by GroupPermissionsTable.groupId
    var permissionId by GroupPermissionsTable.permissionId

    var isEnabled by GroupPermissionsTable.isEnabled

    val group by GroupRow referencedOn GroupPermissionsTable.groupId
    val permission by PermissionRow referencedOn GroupPermissionsTable.permissionId
}
