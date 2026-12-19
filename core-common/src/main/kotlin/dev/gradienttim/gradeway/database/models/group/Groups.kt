/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.group

import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.utilities.serialize.JsonSerializable
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.dao.EntityBatchUpdate
import org.jetbrains.exposed.v1.dao.java.UUIDEntity
import org.jetbrains.exposed.v1.dao.java.UUIDEntityClass
import org.jetbrains.exposed.v1.javatime.timestamp
import java.time.Instant
import java.util.*

object GroupsTable : UUIDTable(name = TableConstants.GROUPS_TABLE_NAME) {
    val name = varchar("name", TableConstants.GROUPS_TABLE_MAX_NAME_LENGTH)
    val defaultWeight = integer("default_weight").default(-1)

    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
}

class GroupRow(id: EntityID<UUID>) : UUIDEntity(id) {
    companion object : UUIDEntityClass<GroupRow>(GroupsTable), JsonSerializable<GroupRow> {
        override fun serialize(data: GroupRow): JsonObject = buildJsonObject {
            put("id", data.id.value.toString())
            put("name", data.name)
            put("defaultWeight", data.defaultWeight)
            put("createdAt", data.createdAt.toEpochMilli())
            put("updatedAt", data.updatedAt.toEpochMilli())
        }

        override fun deserialize(json: JsonObject): GroupRow {
            val id = UUID.fromString(json.getValue("id").jsonPrimitive.content)

            return new(id) {
                name = json.getValue("name").jsonPrimitive.content
                defaultWeight = json.getValue("defaultWeight").jsonPrimitive.int
                createdAt = Instant.ofEpochMilli(json.getValue("createdAt").jsonPrimitive.long)
                updatedAt = Instant.ofEpochMilli(json.getValue("updatedAt").jsonPrimitive.long)
            }
        }
    }

    var name by GroupsTable.name
    var defaultWeight by GroupsTable.defaultWeight

    var createdAt by GroupsTable.createdAt
    var updatedAt by GroupsTable.updatedAt


    override fun flush(batch: EntityBatchUpdate?): Boolean {
        updatedAt = Instant.now()
        return super.flush(batch)
    }
}
