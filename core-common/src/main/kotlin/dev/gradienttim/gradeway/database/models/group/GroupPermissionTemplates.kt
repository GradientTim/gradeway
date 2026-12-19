/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.group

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

object GroupPermissionTemplatesTable : CompositeIdTable(name = TableConstants.GROUP_PERMISSION_TEMPLATES_TABLE_NAME) {
    val groupId = reference(
        name = "group_id",
        refColumn = GroupsTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val permissionTemplateId = reference(
        name = "permission_template_id",
        refColumn = PermissionTemplatesTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    init {
        addIdColumn(groupId)
        addIdColumn(permissionTemplateId)
        uniqueIndex(groupId, permissionTemplateId)
    }
}

class GroupPermissionTemplateRow(id: EntityID<CompositeID>) : CompositeEntity(id) {
    companion object : CompositeEntityClass<GroupPermissionTemplateRow>(GroupPermissionTemplatesTable),
        JsonSerializable<GroupPermissionTemplateRow> {
        override fun serialize(data: GroupPermissionTemplateRow): JsonObject = buildJsonObject {
            put("groupId", data.groupId.value.toString())
            put("permissionTemplateId", data.permissionTemplateId.value.toString())
        }

        override fun deserialize(json: JsonObject): GroupPermissionTemplateRow = new {
            groupId = EntityID(
                id = UUID.fromString(json.getValue("groupId").jsonPrimitive.content),
                table = GroupsTable
            )

            permissionTemplateId = EntityID(
                id = UUID.fromString(json.getValue("permissionTemplateId").jsonPrimitive.content),
                table = PermissionTemplatesTable
            )
        }
    }

    var groupId by GroupPermissionTemplatesTable.groupId
    var permissionTemplateId by GroupPermissionTemplatesTable.permissionTemplateId

    val group by GroupRow referencedOn GroupPermissionTemplatesTable.groupId
    val permissionTemplate by PermissionTemplateRow referencedOn
            GroupPermissionTemplatesTable.permissionTemplateId
}
