/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.role

import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.columns.adventureKey
import dev.gradienttim.gradeway.utilities.serialize.JsonSerializable
import kotlinx.serialization.json.*
import net.kyori.adventure.key.Key
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.dao.java.UUIDEntity
import org.jetbrains.exposed.v1.dao.java.UUIDEntityClass
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant
import java.util.*

object RoleAttributesTable : UUIDTable(name = TableConstants.ROLE_ATTRIBUTES_TABLE_NAME) {
    val roleId = reference(
        name = "role_id",
        refColumn = RolesTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val type = text("type", eagerLoading = true)
    val key = adventureKey("key")
    val value = text("value", eagerLoading = true)

    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }

    init {
        uniqueIndex(roleId, key)
    }
}

class RoleAttributeRow(id: EntityID<UUID>) : UUIDEntity(id) {
    companion object : UUIDEntityClass<RoleAttributeRow>(RoleAttributesTable),
        JsonSerializable<RoleAttributeRow> {
        override fun serialize(data: RoleAttributeRow): JsonObject = buildJsonObject {
            put("roleId", data.roleId.value.toString())
            put("type", data.type)
            put("key", data.key.asString())
            put("value", data.value)
            put("createdAt", data.createdAt.toEpochMilli())
            put("updatedAt", data.updatedAt.toEpochMilli())
        }

        override fun deserialize(json: JsonObject): RoleAttributeRow = new {
            roleId = EntityID(
                id = UUID.fromString(json.getValue("roleId").jsonPrimitive.content),
                table = RolesTable
            )

            type = json.getValue("type").jsonPrimitive.content
            key = Key.key(json.getValue("key").jsonPrimitive.content)
            value = json.getValue("value").jsonPrimitive.content

            createdAt = Instant.ofEpochMilli(json.getValue("createdAt").jsonPrimitive.long)
            updatedAt = Instant.ofEpochMilli(json.getValue("updatedAt").jsonPrimitive.long)
        }
    }

    var roleId by RoleAttributesTable.roleId

    var type by RoleAttributesTable.type
    var key by RoleAttributesTable.key
    var value by RoleAttributesTable.value

    var createdAt by RoleAttributesTable.createdAt
    var updatedAt by RoleAttributesTable.updatedAt

    val role by RoleRow referencedOn RoleAttributesTable.roleId
}
