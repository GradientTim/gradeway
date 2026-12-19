/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.permission

import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.entity.permission.PermissionTemplateEntity
import dev.gradienttim.gradeway.utilities.serialize.JsonSerializable
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.dao.java.UUIDEntity
import org.jetbrains.exposed.v1.dao.java.UUIDEntityClass
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant
import java.util.*

object PermissionTemplatesTable : UUIDTable(name = TableConstants.PERMISSION_TEMPLATES_TABLE_NAME) {
    val name = varchar("name", TableConstants.PERMISSION_TEMPLATES_TABLE_MAX_NAME_LENGTH).uniqueIndex()
    val assignedTo =
        enumeration<PermissionTemplateEntity.AssignedTo>("assigned_to").default(PermissionTemplateEntity.AssignedTo.ALL)

    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
}

class PermissionTemplateRow(id: EntityID<UUID>) : UUIDEntity(id) {
    companion object : UUIDEntityClass<PermissionTemplateRow>(PermissionTemplatesTable),
        JsonSerializable<PermissionTemplateRow> {
        override fun serialize(data: PermissionTemplateRow): JsonObject = buildJsonObject {
            put("id", data.id.value.toString())
            put("name", data.name)
            put("assignedTo", data.assignedTo.name)
            put("createdAt", data.createdAt.toEpochMilli())
            put("updatedAt", data.updatedAt.toEpochMilli())
        }

        override fun deserialize(json: JsonObject): PermissionTemplateRow {
            val id = UUID.fromString(json.getValue("id").jsonPrimitive.content)

            return new(id) {
                name = json.getValue("name").jsonPrimitive.content
                assignedTo = PermissionTemplateEntity.AssignedTo
                    .valueOf(json.getValue("assignedTo").jsonPrimitive.content)

                createdAt = Instant.ofEpochMilli(json.getValue("createdAt").jsonPrimitive.long)
                updatedAt = Instant.ofEpochMilli(json.getValue("updatedAt").jsonPrimitive.long)
            }
        }
    }

    var name by PermissionTemplatesTable.name
    var assignedTo by PermissionTemplatesTable.assignedTo

    var createdAt by PermissionTemplatesTable.createdAt
    var updatedAt by PermissionTemplatesTable.updatedAt
}
