/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.player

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

object PlayerPermissionTemplatesTable : CompositeIdTable(name = TableConstants.PLAYER_PERMISSION_TEMPLATES_TABLE_NAME) {
    val playerId = reference(
        name = "player_id",
        refColumn = PlayersTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val permissionTemplateId = reference(
        name = "permission_template_id",
        refColumn = PermissionTemplatesTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    init {
        addIdColumn(playerId)
        addIdColumn(permissionTemplateId)
        uniqueIndex(playerId, permissionTemplateId)
    }
}

class PlayerPermissionTemplateRow(id: EntityID<CompositeID>) : CompositeEntity(id) {
    companion object : CompositeEntityClass<PlayerPermissionTemplateRow>(PlayerPermissionTemplatesTable),
        JsonSerializable<PlayerPermissionTemplateRow> {
        override fun serialize(data: PlayerPermissionTemplateRow) = buildJsonObject {
            put("playerId", data.playerId.value.toString())
            put("permissionTemplateId", data.permissionTemplateId.value.toString())
        }

        override fun deserialize(json: JsonObject) = new {
            playerId = EntityID(
                id = UUID.fromString(json.getValue("playerId").jsonPrimitive.content),
                table = PlayersTable
            )

            permissionTemplateId = EntityID(
                id = UUID.fromString(json.getValue("permissionTemplateId").jsonPrimitive.content),
                table = PermissionTemplatesTable
            )
        }
    }

    var playerId by PlayerPermissionTemplatesTable.playerId
    var permissionTemplateId by PlayerPermissionTemplatesTable.permissionTemplateId

    val player by PlayerRow referencedOn PlayerPermissionTemplatesTable.playerId
    val permissionTemplate by PermissionTemplateRow referencedOn
            PlayerPermissionTemplatesTable.permissionTemplateId
}
