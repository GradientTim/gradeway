/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.role

import dev.gradienttim.gradeway.constants.TableConstants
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

object RoleParentsTable : CompositeIdTable(name = TableConstants.ROLE_PARENTS_TABLE_NAME) {
    val parentId = reference("parent_id", RolesTable.id)
    val childId = reference("child_id", RolesTable.id, onDelete = ReferenceOption.CASCADE)

    init {
        addIdColumn(parentId)
        addIdColumn(childId)
        uniqueIndex(parentId, childId)
    }
}

class RoleParentRow(id: EntityID<CompositeID>) : CompositeEntity(id) {
    companion object : CompositeEntityClass<RoleParentRow>(RoleParentsTable),
        JsonSerializable<RoleParentRow> {
        override fun serialize(data: RoleParentRow): JsonObject = buildJsonObject {
            put("parentId", data.parentId.value.toString())
            put("childId", data.childId.value.toString())
        }

        override fun deserialize(json: JsonObject): RoleParentRow = new {
            parentId = EntityID(
                id = UUID.fromString(json.getValue("parentId").jsonPrimitive.content),
                table = RolesTable
            )

            childId = EntityID(
                id = UUID.fromString(json.getValue("childId").jsonPrimitive.content),
                table = RolesTable
            )
        }
    }

    var parentId by RoleParentsTable.parentId
    var childId by RoleParentsTable.childId

    val parent by RoleRow referencedOn RoleParentsTable.parentId
    val child by RoleRow referencedOn RoleParentsTable.childId
}
