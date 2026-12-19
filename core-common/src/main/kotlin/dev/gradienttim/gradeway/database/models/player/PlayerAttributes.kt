/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.player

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

object PlayerAttributesTable : UUIDTable(name = TableConstants.PLAYER_ATTRIBUTES_TABLE_NAME) {
    val playerId = reference(
        name = "player_id",
        refColumn = PlayersTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val type = text("type", eagerLoading = true)
    val key = adventureKey("key")
    val value = text("value", eagerLoading = true)

    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }

    init {
        uniqueIndex(playerId, key)
    }
}

class PlayerAttributeRow(id: EntityID<UUID>) : UUIDEntity(id) {
    companion object : UUIDEntityClass<PlayerAttributeRow>(PlayerAttributesTable),
        JsonSerializable<PlayerAttributeRow> {
        override fun serialize(data: PlayerAttributeRow): JsonObject = buildJsonObject {
            put("playerId", data.playerId.value.toString())
            put("type", data.type)
            put("key", data.key.asString())
            put("value", data.value)
            put("createdAt", data.createdAt.toEpochMilli())
            put("updatedAt", data.updatedAt.toEpochMilli())
        }

        override fun deserialize(json: JsonObject): PlayerAttributeRow = new {
            playerId = EntityID(
                id = UUID.fromString(json.getValue("playerId").jsonPrimitive.content),
                table = PlayersTable
            )

            type = json.getValue("type").jsonPrimitive.content
            key = Key.key(json.getValue("key").jsonPrimitive.content)
            value = json.getValue("value").jsonPrimitive.content

            createdAt = Instant.ofEpochMilli(json.getValue("createdAt").jsonPrimitive.long)
            updatedAt = Instant.ofEpochMilli(json.getValue("updatedAt").jsonPrimitive.long)
        }
    }

    var playerId by PlayerAttributesTable.playerId

    var type by PlayerAttributesTable.type
    var key by PlayerAttributesTable.key
    var value by PlayerAttributesTable.value

    var createdAt by PlayerAttributesTable.createdAt
    var updatedAt by PlayerAttributesTable.updatedAt

    val player by PlayerRow referencedOn PlayerAttributesTable.playerId
}
