/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.player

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

object PlayerPermissionsTable : CompositeIdTable(name = TableConstants.PLAYER_PERMISSIONS_TABLE_NAME) {
    val playerId = reference(
        name = "player_id",
        refColumn = PlayersTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val permissionId = reference(
        name = "permission_id",
        refColumn = PermissionsTable.id,
        onDelete = ReferenceOption.CASCADE
    )

    val isEnabled = bool("is_enabled").default(true)

    init {
        addIdColumn(playerId)
        addIdColumn(permissionId)
    }
}

class PlayerPermissionRow(id: EntityID<CompositeID>) : CompositeEntity(id) {
    companion object : CompositeEntityClass<PlayerPermissionRow>(PlayerPermissionsTable),
        JsonSerializable<PlayerPermissionRow> {
        override fun serialize(data: PlayerPermissionRow): JsonObject = buildJsonObject {
            put("playerId", data.playerId.value.toString())
            put("permissionId", data.permissionId.value.toString())
            put("isEnabled", data.isEnabled)
        }

        override fun deserialize(json: JsonObject): PlayerPermissionRow = new {
            playerId = EntityID(
                id = UUID.fromString(json.getValue("playerId").jsonPrimitive.content),
                table = PlayersTable
            )

            permissionId = EntityID(
                id = UUID.fromString(json.getValue("permissionId").jsonPrimitive.content),
                table = PermissionsTable
            )

            isEnabled = json.getValue("isEnabled").jsonPrimitive.boolean
        }
    }

    var playerId by PlayerPermissionsTable.playerId
    var permissionId by PlayerPermissionsTable.permissionId

    var isEnabled by PlayerPermissionsTable.isEnabled

    val player by PlayerRow referencedOn PlayerPermissionsTable.playerId
    val permission by PermissionRow referencedOn PlayerPermissionsTable.permissionId
}
