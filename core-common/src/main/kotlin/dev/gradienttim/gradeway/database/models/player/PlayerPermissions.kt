/*
MIT License
Copyright (c) 2026 GradientTim
*/
package dev.gradienttim.gradeway.database.models.player

import dev.gradienttim.gradeway.constants.TableConstants
import dev.gradienttim.gradeway.database.models.permission.PermissionRow
import dev.gradienttim.gradeway.database.models.permission.PermissionsTable
import dev.gradienttim.gradeway.utilities.serialize.JsonSerializable
import java.time.Instant
import java.util.*
import kotlinx.serialization.json.*
import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.CompositeID
import org.jetbrains.exposed.v1.core.dao.id.CompositeIdTable
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.dao.CompositeEntity
import org.jetbrains.exposed.v1.dao.CompositeEntityClass
import org.jetbrains.exposed.v1.javatime.timestamp

object PlayerPermissionsTable :
  CompositeIdTable(name = TableConstants.PLAYER_PERMISSIONS_TABLE_NAME) {
  val playerId =
    reference(
      name = "player_id",
      refColumn = PlayersTable.id,
      onDelete = ReferenceOption.CASCADE,
    )

  val permissionId =
    reference(
      name = "permission_id",
      refColumn = PermissionsTable.id,
      onDelete = ReferenceOption.CASCADE,
    )

  val isEnabled = bool("is_enabled").default(true)
  val untilAt = timestamp("until_at").nullable()

  init {
    addIdColumn(playerId)
    addIdColumn(permissionId)
  }
}

class PlayerPermissionRow(id: EntityID<CompositeID>) : CompositeEntity(id) {
  companion object :
    CompositeEntityClass<PlayerPermissionRow>(PlayerPermissionsTable),
    JsonSerializable<PlayerPermissionRow> {
    override fun serialize(data: PlayerPermissionRow): JsonObject = buildJsonObject {
      put("playerId", data.playerId.value.toString())
      put("permissionId", data.permissionId.value.toString())
      put("isEnabled", data.isEnabled)
      put("untilAt", data.untilAt?.toEpochMilli())
    }

    override fun deserialize(json: JsonObject): PlayerPermissionRow = new {
      playerId =
        EntityID(
          id = UUID.fromString(json.getValue("playerId").jsonPrimitive.content),
          table = PlayersTable,
        )

      permissionId =
        EntityID(
          id = UUID.fromString(json.getValue("permissionId").jsonPrimitive.content),
          table = PermissionsTable,
        )

      isEnabled = json.getValue("isEnabled").jsonPrimitive.boolean

      // Missing in backups from before permissions could be temporary.
      untilAt = json["untilAt"]?.jsonPrimitive?.longOrNull?.let(Instant::ofEpochMilli)
    }
  }

  var playerId by PlayerPermissionsTable.playerId
  var permissionId by PlayerPermissionsTable.permissionId

  var isEnabled by PlayerPermissionsTable.isEnabled
  var untilAt by PlayerPermissionsTable.untilAt

  val player by PlayerRow referencedOn PlayerPermissionsTable.playerId
  val permission by PermissionRow referencedOn PlayerPermissionsTable.permissionId
}
